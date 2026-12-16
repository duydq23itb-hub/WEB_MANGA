package com.example.cuoi_ki.ui.reader

import com.example.cuoi_ki.ui.components.AssetLinks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder

object ChapterRepository {

    // Giới hạn an toàn để không lặp vô hạn
    private const val MAX_PAGES = 300
    private const val MAX_CHAPTER_SCAN = 200

    // Cho phép nhảy qua tối đa 3 số thứ tự ảnh bị khuyết (ví dụ có 011.jpg và 013.jpg nhưng thiếu 012.jpg)
    private const val MAX_CONSECUTIVE_PAGE_GAPS = 3

    // Các đuôi ảnh sẽ thử cho mỗi trang
    private val extensions = listOf("jpg", "png", "webp", "jpeg")

    // Các kiểu đánh số sẽ thử: 001, 01, 1
    private val numberFormats = listOf("%03d", "%02d", "%d")

    // Chỉ nhận tên file là số + đuôi ảnh: 001.jpg, 01.png, 1.webp ... (bia.png sẽ bị loại)
    private val pageNameRegex = Regex("""^(\d+)\.(jpg|jpeg|png|webp)$""", RegexOption.IGNORE_CASE)

    // Nhận diện tên thư mục chương trong bucket "truyen": "chap 1", "Chap 2", "chapter 3", "chuong 4", hoặc "1"
    private val chapterFolderRegex =
        Regex("""^(?:chap(?:ter)?|chuong|chương)?\s*(\d+)$""", RegexOption.IGNORE_CASE)

    private val jsonParser = Json { ignoreUnknownKeys = true }

    /**
     * Tách tên thư mục truyện từ đường link ảnh bìa / link truyện trên Supabase Storage
     * (VD: "https://.../storage/v1/object/public/truyen/Hiep%20si%20song%20vi%20ngay%20hom%20nay/bia.png"
     *  -> "Hiep si song vi ngay hom nay"), hoặc giữ nguyên nếu truyền trực tiếp tên thư mục.
     */
    fun extractComicFolder(comicFolderOrUrl: String): String {
        val trimmed = comicFolderOrUrl.trim()
        if (!trimmed.startsWith("http://", ignoreCase = true) &&
            !trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return trimmed.trim('/')
        }
        val marker = "/truyen/"
        val idx = trimmed.indexOf(marker, ignoreCase = true)
        if (idx < 0) return trimmed
        val after = trimmed.substring(idx + marker.length)
        val rawSegment = after.substringBefore('/').substringBefore('?')
        return runCatching { URLDecoder.decode(rawSegment, "UTF-8") }
            .getOrDefault(rawSegment.replace("%20", " "))
            .trim()
    }

    /**
     * Lọc danh sách tên mục con trong thư mục truyện (bỏ bia.png, <tên truyện>.png...)
     * và trích xuất số chương đã sắp xếp tăng dần theo tên thư mục (VD: ["bia.png", "chap 1", "chap 2"] -> [1, 2]).
     */
    fun parseChapterFolderNumbers(entryNames: List<String>): List<Int> =
        entryNames.mapNotNull { raw ->
            val clean = raw.trim().trim('/')
            chapterFolderRegex.matchEntire(clean)?.groupValues?.getOrNull(1)?.toIntOrNull()
        }
            .filter { it > 0 }
            .distinct()
            .sorted()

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
     * Hàm kiểm tra thực tế có bao nhiêu chương (thư mục "chap <số>") bên trong đường link thư mục truyện trên Supabase Storage.
     * - Bước 1: Nếu có API Key của Storage host thì gọi trực tiếp API liệt kê thư mục `/storage/v1/object/list/truyen`.
     * - Bước 2: Nếu đọc từ bucket public không cần key, tự động dò song song các thư mục `chap 1`, `chap 2`...
     *   theo từng lô (batch) Coroutines tốc độ cao và trả về danh sách số chương thực tế đang tồn tại.
     */
    suspend fun listChapterNumbers(
        comicFolderOrUrl: String,
        storagePublishableKey: String = ""
    ): List<Int> = withContext(Dispatchers.IO) {
        val folder = extractComicFolder(comicFolderOrUrl)
        if (folder.isBlank()) return@withContext emptyList()

        // 1. Thử liệt kê trực tiếp tên các thư mục con qua Storage List API (nếu có key)
        if (storagePublishableKey.isNotBlank()) {
            val listed = runCatching {
                listChaptersViaStorageApi(comicFolderOrUrl, folder, storagePublishableKey)
            }.getOrNull()
            if (!listed.isNullOrEmpty()) return@withContext listed
        }

        // 2. Dò song song theo đường link public của truyện (không cần secret/anon key)
        val discovered = mutableListOf<Int>()
        val batchSize = 8
        var startChap = 1

        while (startChap <= MAX_CHAPTER_SCAN) {
            val endChap = (startChap + batchSize - 1).coerceAtMost(MAX_CHAPTER_SCAN)
            val hitsInBatch = coroutineScope {
                (startChap..endChap).map { chapNum ->
                    async {
                        if (chapterFolderExists(folder, chapNum)) chapNum else null
                    }
                }.awaitAll().filterNotNull()
            }
            discovered += hitsInBatch

            // Nếu trong cả lô 8 chap liên tiếp không còn thư mục chap nào nữa thì dừng gọn
            if (hitsInBatch.isEmpty()) break
            startChap += batchSize
        }

        discovered.distinct().sorted()
    }

    private fun listChaptersViaStorageApi(
        comicFolderOrUrl: String,
        folder: String,
        apiKey: String
    ): List<Int> {
        val hostBase = if (comicFolderOrUrl.startsWith("http", ignoreCase = true)) {
            val u = URL(comicFolderOrUrl)
            "${u.protocol}://${u.host}"
        } else {
            "https://fcohsizpvtutziwiflub.supabase.co"
        }
        val listUrl = "$hostBase/storage/v1/object/list/truyen"
        val conn = (URL(listUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 8_000
            readTimeout = 8_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("apikey", apiKey)
            setRequestProperty("Authorization", "Bearer $apiKey")
        }
        return try {
            val body = """{"prefix":"${folder.replace("\"", "\\\"")}","limit":300,"offset":0}"""
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            if (conn.responseCode !in 200..299) return emptyList()
            val respText = conn.inputStream.bufferedReader().use { it.readText() }
            val arr = jsonParser.parseToJsonElement(respText).jsonArray
            val names = arr.mapNotNull { el ->
                el.jsonObject["name"]?.jsonPrimitive?.content
            }
            parseChapterFolderNumbers(names)
        } finally {
            conn.disconnect()
        }
    }

    /**
     * Kiểm tra thư mục chương (VD: `<folder>/chap 1` hoặc `<folder>/1`) có tồn tại ảnh trang đầu không.
     */
    private fun chapterFolderExists(comicFolder: String, chapterNumber: Int): Boolean {
        val firstPageCandidates = listOf(
            "001.jpg", "01.jpg", "1.jpg",
            "001.png", "01.png", "1.png",
            "001.webp", "01.webp", "1.webp",
            "002.jpg" // Dự phòng trường hợp thư mục thiếu trang 001 nhưng có từ 002
        )
        val folderPrefixes = listOf(
            "$comicFolder/chap $chapterNumber",
            "$comicFolder/$chapterNumber"
        )
        for (prefix in folderPrefixes) {
            for (fileName in firstPageCandidates) {
                if (existsSafe(AssetLinks.comic("$prefix/$fileName"))) {
                    return true
                }
            }
        }
        return false
    }

    /**
     * Trả về danh sách link ảnh của một chương, đã sắp xếp.
     * Hỗ trợ vượt qua các trang bị đánh số khuyết (ví dụ có 011.jpg rồi nhảy sang 013.jpg thiếu 012.jpg).
     */
    suspend fun listPageUrls(comicFolderOrUrl: String, chapterNumber: Int): List<String> =
        withContext(Dispatchers.IO) {
            val comicFolder = extractComicFolder(comicFolderOrUrl)
            val primaryPrefix = "$comicFolder/chap $chapterNumber"
            val altPrefix = "$comicFolder/$chapterNumber"

            var activePrefix = primaryPrefix
            val foundNames = mutableListOf<String>()

            var lastFormat: String? = null
            var lastExt: String? = null
            var consecutiveGaps = 0

            var page = 1
            while (page <= MAX_PAGES) {
                val orderedCandidates = if (lastFormat != null && lastExt != null) {
                    // Khi đã nhận diện được quy tắc đặt tên (VD: %03d.jpg), ưu tiên thử đúng định dạng đó trước để cực nhanh
                    val fastName = "${lastFormat!!.format(page)}.$lastExt"
                    if (consecutiveGaps > 0) {
                        listOf(fastName)
                    } else {
                        listOf(fastName) + candidateNames(page).filterNot { it == fastName }
                    }
                } else {
                    candidateNames(page)
                }

                var matchedName = orderedCandidates.firstOrNull {
                    exists(AssetLinks.comic("$activePrefix/$it"))
                }

                // Nếu ngay trang 1 không nằm ở "chap X", thử kiểm tra thư mục tên số thuần "X"
                if (matchedName == null && page == 1 && foundNames.isEmpty()) {
                    matchedName = orderedCandidates.firstOrNull {
                        exists(AssetLinks.comic("$altPrefix/$it"))
                    }
                    if (matchedName != null) {
                        activePrefix = altPrefix
                    }
                }

                if (matchedName != null) {
                    foundNames += matchedName
                    consecutiveGaps = 0
                    val num = matchedName.substringBeforeLast('.')
                    lastFormat = numberFormats.firstOrNull { it.format(page) == num } ?: lastFormat
                    lastExt = matchedName.substringAfterLast('.')
                } else {
                    if (foundNames.isEmpty() && page >= 2) break
                    consecutiveGaps++
                    if (consecutiveGaps > MAX_CONSECUTIVE_PAGE_GAPS) break
                }
                page++
            }

            filterAndSortPages(foundNames).map { AssetLinks.comic("$activePrefix/$it") }
        }

    private fun existsSafe(url: String): Boolean =
        runCatching { exists(url) }.getOrDefault(false)

    /** true nếu file tồn tại; false nếu 400/404; lỗi mạng hoặc lỗi khác thì ném exception. */
    private fun exists(url: String): Boolean {
        val conn = URL(url).openConnection() as HttpURLConnection
        return try {
            conn.requestMethod = "HEAD"
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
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
