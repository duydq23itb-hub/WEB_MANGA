package com.example.cuoi_ki.data.local

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.net.Uri
import com.example.cuoi_ki.ui.home.Comic
import com.example.cuoi_ki.ui.reader.ChapterRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class OfflineChapterRecord(
    val comicId: Int,
    val chapterNumber: Int,
    val comicTitle: String,
    val comicFolder: String,
    val coverUri: String,
    val localPageUris: List<String>,
    val textContent: String,
    val localAudioUri: String,
    val downloadedAt: Long
) {
    fun toUiComic(): Comic = Comic(
        id = comicId,
        title = comicTitle,
        likes = "Offline",
        coverUrl = coverUri,
        bannerUrl = coverUri,
        folder = comicFolder
    )
}

/**
 * Cơ sở dữ liệu SQLite cục bộ lưu trữ các chương truyện đã tải về máy (Ảnh bìa, Trang truyện, Văn bản chữ, File MP3)
 * phục vụ đọc & nghe truyện 100% Offline khi mất kết nối Internet (Khớp Tab "TẢI VỀ" 57:507 trên Figma).
 */
class OfflineChapterDatabase(private val appContext: Context) :
    SQLiteOpenHelper(appContext, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_NAME (
                comic_id INTEGER NOT NULL,
                chapter_number INTEGER NOT NULL,
                comic_title TEXT NOT NULL,
                comic_folder TEXT NOT NULL,
                cover_uri TEXT NOT NULL,
                page_uris TEXT NOT NULL,
                text_content TEXT NOT NULL,
                audio_uri TEXT NOT NULL,
                downloaded_at INTEGER NOT NULL,
                PRIMARY KEY (comic_id, chapter_number)
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_NAME")
        onCreate(db)
    }

    suspend fun getAllDownloaded(): List<OfflineChapterRecord> = withContext(Dispatchers.IO) {
        val list = mutableListOf<OfflineChapterRecord>()
        readableDatabase.query(
            TABLE_NAME,
            null,
            null,
            null,
            null,
            null,
            "downloaded_at DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val pagesRaw = cursor.getString(cursor.getColumnIndexOrThrow("page_uris"))
                list += OfflineChapterRecord(
                    comicId = cursor.getInt(cursor.getColumnIndexOrThrow("comic_id")),
                    chapterNumber = cursor.getInt(cursor.getColumnIndexOrThrow("chapter_number")),
                    comicTitle = cursor.getString(cursor.getColumnIndexOrThrow("comic_title")),
                    comicFolder = cursor.getString(cursor.getColumnIndexOrThrow("comic_folder")),
                    coverUri = cursor.getString(cursor.getColumnIndexOrThrow("cover_uri")),
                    localPageUris = pagesRaw.split("|").filter { it.isNotBlank() },
                    textContent = cursor.getString(cursor.getColumnIndexOrThrow("text_content")),
                    localAudioUri = cursor.getString(cursor.getColumnIndexOrThrow("audio_uri")),
                    downloadedAt = cursor.getLong(cursor.getColumnIndexOrThrow("downloaded_at"))
                )
            }
        }
        list
    }

    /**
     * Tải toàn bộ dữ liệu của 1 chương (Ảnh bìa + các trang ảnh + văn bản + file MP3 nếu có) xuống bộ nhớ máy & lưu vào SQLite
     */
    suspend fun downloadChapter(
        comic: Comic,
        chapterNumber: Int,
        knownPageUrls: List<String>,
        textContent: String,
        audioUrl: String
    ): Result<OfflineChapterRecord> = withContext(Dispatchers.IO) {
        runCatching {
            val chapterDir = File(appContext.filesDir, "offline/comic_${comic.id}/chap_$chapterNumber").apply {
                mkdirs()
            }

            // 1. Tải ảnh bìa
            val localCover = downloadFileIfPossible(
                urlStr = comic.coverUrl,
                destFile = File(chapterDir, "cover.jpg")
            ) ?: comic.coverUrl

            // 2. Lấy danh sách URL ảnh trang truyện (nếu có) và tải về máy (giới hạn 35 trang để nhanh gọn)
            val remotePages = knownPageUrls.ifEmpty {
                runCatching { ChapterRepository.listPageUrls(comic.folder, chapterNumber) }
                    .getOrDefault(emptyList())
            }
            val localPages = remotePages.take(35).mapIndexedNotNull { idx, pageUrl ->
                val ext = pageUrl.substringAfterLast('.', "jpg").take(4)
                downloadFileIfPossible(
                    urlStr = pageUrl,
                    destFile = File(chapterDir, "page_%03d.$ext".format(idx + 1))
                )
            }

            // 3. Tải file MP3 nghe truyện (nếu chương có gắn link HTTP audio)
            val localAudio = if (audioUrl.startsWith("http", ignoreCase = true)) {
                downloadFileIfPossible(
                    urlStr = audioUrl,
                    destFile = File(chapterDir, "audio.mp3")
                ) ?: ""
            } else {
                audioUrl
            }

            val finalText = textContent.ifBlank {
                "Bản lưu Offline của truyện ${comic.title} - Chương $chapterNumber. Bạn có thể đọc hoặc bấm nút Nghe truyện bằng giọng đọc Tiếng Việt ngay cả khi không có kết nối Internet."
            }

            val now = System.currentTimeMillis()
            val values = ContentValues().apply {
                put("comic_id", comic.id)
                put("chapter_number", chapterNumber)
                put("comic_title", comic.title)
                put("comic_folder", comic.folder)
                put("cover_uri", localCover)
                put("page_uris", localPages.joinToString("|"))
                put("text_content", finalText)
                put("audio_uri", localAudio)
                put("downloaded_at", now)
            }

            writableDatabase.insertWithOnConflict(
                TABLE_NAME,
                null,
                values,
                SQLiteDatabase.CONFLICT_REPLACE
            )

            OfflineChapterRecord(
                comicId = comic.id,
                chapterNumber = chapterNumber,
                comicTitle = comic.title,
                comicFolder = comic.folder,
                coverUri = localCover,
                localPageUris = localPages,
                textContent = finalText,
                localAudioUri = localAudio,
                downloadedAt = now
            )
        }
    }

    suspend fun removeDownloadedChapter(comicId: Int, chapterNumber: Int) = withContext(Dispatchers.IO) {
        writableDatabase.delete(
            TABLE_NAME,
            "comic_id = ? AND chapter_number = ?",
            arrayOf(comicId.toString(), chapterNumber.toString())
        )
        File(appContext.filesDir, "offline/comic_$comicId/chap_$chapterNumber").deleteRecursively()
    }

    private fun downloadFileIfPossible(urlStr: String, destFile: File): String? {
        if (urlStr.isBlank() || !urlStr.startsWith("http", ignoreCase = true)) return null
        return runCatching {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 15_000
            }
            try {
                if (conn.responseCode in 200..299) {
                    conn.inputStream.use { input ->
                        destFile.outputStream().use { out -> input.copyTo(out) }
                    }
                    Uri.fromFile(destFile).toString()
                } else null
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    companion object {
        private const val DB_NAME = "drawnrealm_offline.db"
        private const val DB_VERSION = 1
        private const val TABLE_NAME = "offline_chapters"
    }
}
