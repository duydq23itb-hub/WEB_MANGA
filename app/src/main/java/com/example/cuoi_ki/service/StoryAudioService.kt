package com.example.cuoi_ki.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.cuoi_ki.MainActivity
import com.example.cuoi_ki.R

/**
 * Foreground Service giữ cho âm thanh Nghe truyện (cả MP3 ExoPlayer lẫn giọng đọc TTS Tiếng Việt)
 * tiếp tục phát mượt mà ngay cả khi người dùng thoát ra màn hình chính hoặc khóa màn hình điện thoại,
 * đồng thời hiển thị thanh điều khiển التام dừng / Phát tiếp / Dừng trên thanh Notification.
 */
class StoryAudioService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE -> {
                onRemoteAction?.invoke(ACTION_TOGGLE)
            }
            ACTION_STOP -> {
                onRemoteAction?.invoke(ACTION_STOP)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
            ACTION_UPDATE -> {
                val title = intent.getStringExtra(EXTRA_TITLE) ?: "Đang nghe truyện"
                val subtitle = intent.getStringExtra(EXTRA_SUBTITLE) ?: "DrawnRealm Audio"
                val isPlaying = intent.getBooleanExtra(EXTRA_IS_PLAYING, true)
                val notification = buildNotification(title, subtitle, isPlaying)
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        startForeground(
                            NOTIFICATION_ID,
                            notification,
                            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                        )
                    } else {
                        startForeground(NOTIFICATION_ID, notification)
                    }
                } catch (_: Exception) {
                    // Trường hợp Android 13+ chưa cấp quyền POST_NOTIFICATIONS thì vẫn chạy an toàn không crash
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Nghe truyện DrawnRealm",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Điều khiển phát âm thanh nghe truyện nền"
                setShowBadge(false)
            }
            mgr.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(title: String, subtitle: String, isPlaying: Boolean): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, StoryAudioService::class.java).apply { action = ACTION_TOGGLE },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, StoryAudioService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setContentIntent(openAppIntent)
            .setOngoing(isPlaying)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(
                if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (isPlaying) "Tạm dừng" else "Phát tiếp",
                toggleIntent
            )
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Tắt",
                stopIntent
            )
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "drawnrealm_audio_channel"
        private const val NOTIFICATION_ID = 2026

        const val ACTION_UPDATE = "com.example.cuoi_ki.AUDIO_UPDATE"
        const val ACTION_TOGGLE = "com.example.cuoi_ki.AUDIO_TOGGLE"
        const val ACTION_STOP = "com.example.cuoi_ki.AUDIO_STOP"

        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_SUBTITLE = "extra_subtitle"
        private const val EXTRA_IS_PLAYING = "extra_is_playing"

        @Volatile
        var onRemoteAction: ((String) -> Unit)? = null

        fun syncForegroundNotification(
            context: Context,
            title: String,
            subtitle: String,
            isPlaying: Boolean
        ) {
            val intent = Intent(context, StoryAudioService::class.java).apply {
                action = ACTION_UPDATE
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_SUBTITLE, subtitle)
                putExtra(EXTRA_IS_PLAYING, isPlaying)
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun stopService(context: Context) {
            runCatching {
                context.stopService(Intent(context, StoryAudioService::class.java))
            }
        }
    }
}
