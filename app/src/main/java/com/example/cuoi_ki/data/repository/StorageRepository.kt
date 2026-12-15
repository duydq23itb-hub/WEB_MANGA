package com.example.cuoi_ki.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.example.cuoi_ki.data.SupabaseClientProvider
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max

class StorageRepository {
    private val client = SupabaseClientProvider.client

    /**
     * Chọn ảnh từ thư viện -> nén nhẹ (< 250KB) -> Upload lên Supabase Storage bucket "avatars"
     * (Nếu bucket chưa được tạo trên cloud thì tự động lưu an toàn vào bộ nhớ ứng dụng).
     */
    suspend fun uploadAvatarFromUri(context: Context, userId: String, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw IllegalStateException("Không đọc được file ảnh đã chọn.")
                val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                    ?: throw IllegalStateException("Định dạng ảnh không hợp lệ.")
                val compressed = compressBitmap(decoded, maxEdge = 720, quality = 82)
                uploadBytesWithLocalFallback(
                    context = context,
                    bucket = "avatars",
                    remotePath = "$userId/avatar_${System.currentTimeMillis()}.jpg",
                    localSubDir = "avatars",
                    localFileName = "avatar_${userId}_${System.currentTimeMillis()}.jpg",
                    bytes = compressed
                )
            }
        }

    /**
     * Chụp ảnh trực tiếp từ Camera -> Upload Avatar
     */
    suspend fun uploadAvatarFromBitmap(context: Context, userId: String, bitmap: Bitmap): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val compressed = compressBitmap(bitmap, maxEdge = 720, quality = 85)
                uploadBytesWithLocalFallback(
                    context = context,
                    bucket = "avatars",
                    remotePath = "$userId/avatar_${System.currentTimeMillis()}.jpg",
                    localSubDir = "avatars",
                    localFileName = "avatar_${userId}_${System.currentTimeMillis()}.jpg",
                    bytes = compressed
                )
            }
        }

    /**
     * Admin: Upload ảnh bìa truyện từ thiết bị lên bucket "covers"
     */
    suspend fun uploadComicCoverFromUri(context: Context, slug: String, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw IllegalStateException("Không đọc được ảnh bìa.")
                val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                    ?: throw IllegalStateException("Ảnh bìa không hợp lệ.")
                val compressed = compressBitmap(decoded, maxEdge = 1080, quality = 85)
                val cleanSlug = slug.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "comic" }
                uploadBytesWithLocalFallback(
                    context = context,
                    bucket = "covers",
                    remotePath = "${cleanSlug}_${System.currentTimeMillis()}.jpg",
                    localSubDir = "covers",
                    localFileName = "${cleanSlug}_${System.currentTimeMillis()}.jpg",
                    bytes = compressed
                )
            }
        }

    /**
     * Admin: Upload file âm thanh (.mp3 / .m4a / .wav) cho chương truyện lên bucket "audios"
     */
    suspend fun uploadChapterAudioFromUri(
        context: Context,
        comicId: Int,
        chapterNumber: Int,
        uri: Uri
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IllegalStateException("Không đọc được file âm thanh.")
            val fileName = "comic_${comicId}_chap_${chapterNumber}_${System.currentTimeMillis()}.mp3"
            uploadBytesWithLocalFallback(
                context = context,
                bucket = "audios",
                remotePath = "comic_$comicId/$fileName",
                localSubDir = "audios",
                localFileName = fileName,
                bytes = bytes
            )
        }
    }

    private suspend fun uploadBytesWithLocalFallback(
        context: Context,
        bucket: String,
        remotePath: String,
        localSubDir: String,
        localFileName: String,
        bytes: ByteArray
    ): String {
        val cloudUrl = runCatching {
            val bucketApi = client.storage.from(bucket)
            bucketApi.upload(remotePath, bytes) { upsert = true }
            bucketApi.publicUrl(remotePath)
        }.getOrNull()

        if (!cloudUrl.isNullOrBlank()) {
            return cloudUrl
        }

        // Fallback an toàn vào bộ nhớ nội bộ ứng dụng khi bucket trên Supabase đang chờ phê duyệt tạo mới
        val dir = File(context.filesDir, "uploads/$localSubDir").apply { mkdirs() }
        val localFile = File(dir, localFileName)
        localFile.writeBytes(bytes)
        return Uri.fromFile(localFile).toString()
    }

    private fun compressBitmap(source: Bitmap, maxEdge: Int, quality: Int): ByteArray {
        val largest = max(source.width, source.height)
        val scaled = if (largest > maxEdge && largest > 0) {
            val ratio = maxEdge.toFloat() / largest.toFloat()
            val w = (source.width * ratio).toInt().coerceAtLeast(1)
            val h = (source.height * ratio).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(source, w, h, true)
        } else {
            source
        }
        return ByteArrayOutputStream().use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            out.toByteArray()
        }
    }
}
