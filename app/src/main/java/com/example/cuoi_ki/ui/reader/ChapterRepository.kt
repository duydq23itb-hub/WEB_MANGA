package com.example.cuoi_ki.ui.reader

import com.example.cuoi_ki.ui.components.AssetLinks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

object ChapterRepository {

    // Giới hạn an toàn để không lặp vô hạn nếu có lỗi lạ
    private const val MAX_PAGES = 300

    // Các đuôi ảnh sẽ thử cho mỗi trang
    private val extensions = listOf("jpg", "png", "webp", "jpeg")

    // Các kiểu đánh số sẽ thử: 001, 01, 1
    private val numberFormats = listOf("%03d", "%02d", "%d")

    // Chỉ nhận tên file là số + đuôi ảnh: 001.jpg, 01.png, 1.webp ... (bia.png sẽ bị loại)
    private val pageNameRegex = Regex("""^(\d+)\.(jpg|jpeg|png|webp)$""", RegexOption.IGNORE_CASE)

    /** Lọc tên ảnh trang truyện và sắp xếp theo giá trị số từ bé đến lớn (1, 01, 001 đều tính là 1). */
    fun filterAndSortPages(names: List<String>): List<String> =
        names.mapNotNull { name ->
            pageNameRegex.matchEntire(name)?.let { name to it.groupValues[1].toInt() }
        }
            .sortedBy { it.second }
            .map { it.first }

    /** Tạo danh sách tên file có thể có của trang [page], không trùng nhau. */
    private fun candidateNames(page: Int): List<String> =
        numberFormats
            .map { fmt -> fmt.format(page) }
            .distinct()
            .flatMap { num -> extensions.map { ext -> "$num.$ext" } }

    /**
     * Trả về danh sách link ảnh của một chương, đã sắp xếp.
     * Dò lần lượt trang 1, 2, 3... (chấp nhận 001 / 01 / 1) đến khi không còn ảnh thì dừng.
     */
    suspend fun listPageUrls(comicFolder: String, chapterNumber: Int): List<String> =
        withContext(Dispatchers.IO) {
            val prefix = "$comicFolder/chap $chapterNumber"
            val foundNames = mutableListOf<String>()

            // Nhớ kiểu tên của trang trước để thử trước, đỡ tốn request
            var lastFormat: String? = null
            var lastExt: String? = null

            var page = 1
            while (page <= MAX_PAGES) {
                val candidates = candidateNames(page).sortedBy { name ->
                    val ext = name.substringAfterLast('.')
                    val num = name.substringBeforeLast('.')
                    val matchesFormat = lastFormat != null && lastFormat!!.format(page) == num
                    val matchesExt = lastExt == ext
                    when {
                        matchesFormat && matchesExt -> 0
                        matchesFormat || matchesExt -> 1
                        else -> 2
                    }
                }

                val name = candidates.firstOrNull { exists(AssetLinks.comic("$prefix/$it")) }
                    ?: break

                foundNames += name
                val num = name.substringBeforeLast('.')
                lastFormat = numberFormats.firstOrNull { it.format(page) == num }
                lastExt = name.substringAfterLast('.')
                page++
            }

            filterAndSortPages(foundNames).map { AssetLinks.comic("$prefix/$it") }
        }

    /** true nếu file tồn tại; false nếu 400/404; lỗi mạng hoặc lỗi khác thì ném exception. */
    private fun exists(url: String): Boolean {
        val conn = URL(url).openConnection() as HttpURLConnection
        return try {
            conn.requestMethod = "HEAD"
            conn.connectTimeout = 15_000
            conn.readTimeout = 15_000
            when (val code = conn.responseCode) {
                in 200..299 -> true
                400, 404 -> false
                else -> throw IllegalStateException("HTTP $code")
            }
        } finally {
            conn.disconnect()
        }
    }
}