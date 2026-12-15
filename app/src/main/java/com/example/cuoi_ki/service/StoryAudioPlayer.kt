package com.example.cuoi_ki.service

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class AudioUiState(
    val isVisible: Boolean = false,
    val isPlaying: Boolean = false,
    val comicId: Int = 0,
    val comicTitle: String = "",
    val chapterNumber: Int = 1,
    val currentSentence: String = "",
    val timeLabel: String = "",
    val speed: Float = 1.0f,
    val isTtsMode: Boolean = true,
    val progressFraction: Float = 0f,
    val currentPositionMs: Long = 0L,
    val sleepTimerMinutes: Int = 0 // 0 = Tắt, 15, 30, 60
)

class StoryAudioPlayer(
    context: Context,
    private val onProgressSaved: (comicId: Int, chapterNumber: Int, positionMs: Long) -> Unit = { _, _, _ -> }
) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val exoPlayer: ExoPlayer = ExoPlayer.Builder(appContext)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
                .build(),
            /* handleAudioFocus = */ true
        )
        .setWakeMode(C.WAKE_MODE_NETWORK)
        .build()

    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private var sentences: List<String> = emptyList()
    private var currentSentenceIndex: Int = 0
    private var lastSavedSec: Long = -1L

    private val _state = MutableStateFlow(AudioUiState())
    val state: StateFlow<AudioUiState> = _state.asStateFlow()

    private val sleepRunnable = Runnable {
        pause()
        _state.value = _state.value.copy(sleepTimerMinutes = 0)
    }

    private val positionPoller = object : Runnable {
        override fun run() {
            if (!_state.value.isTtsMode && _state.value.isVisible) {
                val dur = exoPlayer.duration.coerceAtLeast(1L)
                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                val frac = if (exoPlayer.duration > 0) (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f) else 0f
                _state.value = _state.value.copy(
                    progressFraction = frac,
                    currentPositionMs = pos,
                    timeLabel = if (exoPlayer.duration > 0) "${formatTimeMs(pos)} / ${formatTimeMs(dur)}" else "Đang tải Audio..."
                )

                val sec = pos / 1000L
                if (exoPlayer.isPlaying && sec > 0 && sec % 5L == 0L && sec != lastSavedSec) {
                    lastSavedSec = sec
                    onProgressSaved(_state.value.comicId, _state.value.chapterNumber, pos)
                }
            }
            if (_state.value.isVisible) {
                mainHandler.postDelayed(this, 500L)
            }
        }
    }

    init {
        StoryAudioService.onRemoteAction = { action ->
            mainHandler.post {
                when (action) {
                    StoryAudioService.ACTION_TOGGLE -> togglePlayPause()
                    StoryAudioService.ACTION_STOP -> close()
                }
            }
        }

        tts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val viLocale = Locale.forLanguageTag("vi-VN")
                val res = tts?.setLanguage(viLocale)
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts?.language = Locale.getDefault()
                }
                ttsReady = true
                if (_state.value.isVisible && _state.value.isTtsMode && _state.value.isPlaying) {
                    speakCurrentSentence()
                }
            }
        }.apply {
            setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = Unit

                override fun onDone(utteranceId: String?) {
                    mainHandler.post {
                        val nextIdx = currentSentenceIndex + 1
                        if (nextIdx < sentences.size && _state.value.isPlaying) {
                            currentSentenceIndex = nextIdx
                            speakCurrentSentence()
                        } else if (nextIdx >= sentences.size) {
                            currentSentenceIndex = 0
                            _state.value = _state.value.copy(
                                isPlaying = false,
                                progressFraction = 1f,
                                timeLabel = "Hoàn thành",
                                currentSentence = "Đã phát xong chương ${_state.value.chapterNumber}."
                            )
                            pushNotification()
                        }
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    mainHandler.post {
                        _state.value = _state.value.copy(isPlaying = false)
                        pushNotification()
                    }
                }
            })
        }

        exoPlayer.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (!_state.value.isTtsMode && _state.value.isVisible) {
                    _state.value = _state.value.copy(isPlaying = isPlaying)
                    pushNotification()
                    if (!isPlaying && exoPlayer.currentPosition > 0) {
                        onProgressSaved(_state.value.comicId, _state.value.chapterNumber, exoPlayer.currentPosition)
                    }
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED && !_state.value.isTtsMode) {
                    _state.value = _state.value.copy(isPlaying = false, progressFraction = 1f)
                    onProgressSaved(_state.value.comicId, _state.value.chapterNumber, 0L)
                    pushNotification()
                }
            }
        })
    }

    /**
     * Bắt đầu nghe 1 chương truyện:
     * - Ưu tiên phát file MP3/WAV (online hoặc đã tải offline) qua Media3 ExoPlayer + tiếp tục từ vị trí dừng trước đó (`resumePositionMs`).
     * - Nếu chương chưa có file MP3 -> đọc tự động `textContent` bằng giọng đọc Tiếng Việt (Text-to-Speech).
     */
    fun startChapter(
        comicId: Int,
        comicTitle: String,
        chapterNumber: Int,
        audioUrl: String,
        textContent: String,
        resumePositionMs: Long = 0L
    ) {
        stopInternal()
        lastSavedSec = -1L

        if (audioUrl.isNotBlank()) {
            _state.value = _state.value.copy(
                isVisible = true,
                isPlaying = true,
                comicId = comicId,
                comicTitle = comicTitle,
                chapterNumber = chapterNumber,
                isTtsMode = false,
                currentSentence = if (resumePositionMs > 2000L) {
                    "Phát tiếp Audio từ ${formatTimeMs(resumePositionMs)}..."
                } else {
                    "Đang phát bản thu âm Audio..."
                },
                timeLabel = "00:00",
                progressFraction = 0f,
                currentPositionMs = resumePositionMs
            )
            exoPlayer.setMediaItem(MediaItem.fromUri(audioUrl))
            exoPlayer.playbackParameters = PlaybackParameters(_state.value.speed)
            exoPlayer.prepare()
            if (resumePositionMs > 1000L) {
                exoPlayer.seekTo(resumePositionMs)
            }
            exoPlayer.play()
            pushNotification()
            mainHandler.post(positionPoller)
        } else {
            val narration = textContent.ifBlank {
                "Bạn đang nghe truyện $comicTitle, chương $chapterNumber trên ứng dụng DrawnRealm. " +
                    "Chương truyện mở ra những diễn biến kịch tính mới trên hành trình của nhân vật chính."
            }
            sentences = narration
                .split(Regex("(?<=[.!?…\\n])\\s+"))
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .ifEmpty { listOf(narration) }
            currentSentenceIndex = 0

            _state.value = _state.value.copy(
                isVisible = true,
                isPlaying = true,
                comicId = comicId,
                comicTitle = comicTitle,
                chapterNumber = chapterNumber,
                isTtsMode = true,
                progressFraction = 0f,
                timeLabel = "Câu 1/${sentences.size}",
                currentSentence = sentences.firstOrNull().orEmpty()
            )
            tts?.setSpeechRate(_state.value.speed)
            pushNotification()
            speakCurrentSentence()
        }
    }

    private fun speakCurrentSentence() {
        if (!ttsReady || sentences.isEmpty()) return
        val sentence = sentences.getOrElse(currentSentenceIndex) { return }
        val total = sentences.size.coerceAtLeast(1)
        val progress = (currentSentenceIndex.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        _state.value = _state.value.copy(
            currentSentence = sentence,
            timeLabel = "Câu ${currentSentenceIndex + 1}/$total",
            progressFraction = progress,
            isPlaying = true
        )
        pushNotification()
        tts?.speak(sentence, TextToSpeech.QUEUE_FLUSH, null, "sentence_$currentSentenceIndex")
    }

    fun seekToFraction(fraction: Float) {
        val clamped = fraction.coerceIn(0f, 1f)
        if (_state.value.isTtsMode) {
            if (sentences.isEmpty()) return
            currentSentenceIndex = ((sentences.size - 1) * clamped).toInt().coerceIn(0, sentences.lastIndex)
            _state.value = _state.value.copy(
                progressFraction = clamped,
                currentSentence = sentences[currentSentenceIndex],
                timeLabel = "Câu ${currentSentenceIndex + 1}/${sentences.size}"
            )
            if (_state.value.isPlaying) {
                speakCurrentSentence()
            }
        } else {
            val dur = exoPlayer.duration
            if (dur > 0) {
                val targetMs = (dur * clamped).toLong()
                exoPlayer.seekTo(targetMs)
                _state.value = _state.value.copy(
                    progressFraction = clamped,
                    currentPositionMs = targetMs,
                    timeLabel = "${formatTimeMs(targetMs)} / ${formatTimeMs(dur)}"
                )
            }
        }
    }

    fun togglePlayPause() {
        if (_state.value.isPlaying) pause() else resume()
    }

    fun pause() {
        if (_state.value.isTtsMode) {
            tts?.stop()
            _state.value = _state.value.copy(isPlaying = false)
            pushNotification()
        } else {
            exoPlayer.pause()
        }
    }

    fun resume() {
        if (_state.value.isTtsMode) {
            if (sentences.isNotEmpty()) {
                speakCurrentSentence()
            }
        } else {
            if (exoPlayer.playbackState == Player.STATE_ENDED) {
                exoPlayer.seekTo(0)
            }
            exoPlayer.play()
        }
    }

    fun cycleSpeed() {
        val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
        val idx = speeds.indexOfFirst { it == _state.value.speed }
        val nextSpeed = speeds[(idx + 1) % speeds.size]
        _state.value = _state.value.copy(speed = nextSpeed)

        exoPlayer.playbackParameters = PlaybackParameters(nextSpeed)
        tts?.setSpeechRate(nextSpeed)
        if (_state.value.isTtsMode && _state.value.isPlaying) {
            speakCurrentSentence()
        }
    }

    fun cycleSleepTimer() {
        val options = listOf(0, 15, 30, 60)
        val idx = options.indexOf(_state.value.sleepTimerMinutes)
        val nextMinutes = options[(idx + 1) % options.size]
        mainHandler.removeCallbacks(sleepRunnable)
        if (nextMinutes > 0) {
            mainHandler.postDelayed(sleepRunnable, nextMinutes * 60_000L)
        }
        _state.value = _state.value.copy(sleepTimerMinutes = nextMinutes)
    }

    fun close() {
        if (!_state.value.isTtsMode && exoPlayer.currentPosition > 0) {
            onProgressSaved(_state.value.comicId, _state.value.chapterNumber, exoPlayer.currentPosition)
        }
        stopInternal()
        StoryAudioService.stopService(appContext)
        _state.value = AudioUiState()
    }

    private fun pushNotification() {
        val s = _state.value
        if (!s.isVisible) return
        StoryAudioService.syncForegroundNotification(
            context = appContext,
            title = "${s.comicTitle} • Chương ${s.chapterNumber}",
            subtitle = s.currentSentence.ifBlank { s.timeLabel },
            isPlaying = s.isPlaying
        )
    }

    private fun stopInternal() {
        mainHandler.removeCallbacks(positionPoller)
        exoPlayer.stop()
        tts?.stop()
    }

    fun release() {
        StoryAudioService.onRemoteAction = null
        mainHandler.removeCallbacks(sleepRunnable)
        stopInternal()
        StoryAudioService.stopService(appContext)
        exoPlayer.release()
        tts?.shutdown()
    }

    companion object {
        fun formatTimeMs(ms: Long): String {
            val totalSec = (ms / 1000L).coerceAtLeast(0L)
            val m = totalSec / 60L
            val s = totalSec % 60L
            return String.format(Locale.US, "%02d:%02d", m, s)
        }
    }
}
