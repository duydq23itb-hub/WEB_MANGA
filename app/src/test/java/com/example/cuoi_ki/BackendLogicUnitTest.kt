package com.example.cuoi_ki

import androidx.compose.ui.graphics.Color
import com.example.cuoi_ki.data.local.OfflineChapterRecord
import com.example.cuoi_ki.data.model.ChapterDto
import com.example.cuoi_ki.data.model.ComicDto
import com.example.cuoi_ki.data.model.ComicRatingDto
import com.example.cuoi_ki.data.model.CommentDto
import com.example.cuoi_ki.data.model.GenreDto
import com.example.cuoi_ki.data.model.ProfileDto
import com.example.cuoi_ki.data.model.UserComicProgressDto
import com.example.cuoi_ki.data.repository.ComicRepository
import com.example.cuoi_ki.service.StoryAudioPlayer
import com.example.cuoi_ki.ui.detail.formatCount
import com.example.cuoi_ki.ui.reader.ChapterRepository
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Bộ Unit Test kiểm thử toàn bộ nghiệp vụ Backend, JSON Serialization,
 * Audio Time Formatter, thuật toán lọc trang ảnh, tính điểm Rating và Offline Mapper.
 */
class BackendLogicUnitTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun formatCount_formatsNumbersCorrectly() {
        assertEquals("0", formatCount(0))
        assertEquals("425", formatCount(425))
        assertEquals("1k", formatCount(1000))
        assertEquals("1.5k", formatCount(1500))
        assertEquals("34.3k", formatCount(34300))
    }

    @Test
    fun storyAudioPlayer_formatTimeMs_formatsMinutesAndSeconds() {
        assertEquals("00:00", StoryAudioPlayer.formatTimeMs(0L))
        assertEquals("00:00", StoryAudioPlayer.formatTimeMs(-1500L))
        assertEquals("01:05", StoryAudioPlayer.formatTimeMs(65_000L))
        assertEquals("12:34", StoryAudioPlayer.formatTimeMs(754_200L))
    }

    @Test
    fun chapterRepository_filterAndSortPages_filtersInvalidAndSortsNumerically() {
        val rawFiles = listOf(
            "010.jpg",
            "bia.png",
            "002.jpg",
            "1.png",
            "thumb_cover.webp",
            "03.webp",
            "notes.txt"
        )
        val sorted = ChapterRepository.filterAndSortPages(rawFiles)
        assertEquals(listOf("1.png", "002.jpg", "03.webp", "010.jpg"), sorted)
    }

    @Test
    fun chapterRepository_extractComicFolder_parsesSupabaseUrlAndRawFolder() {
        val fullUrl =
            "https://fcohsizpvtutziwiflub.supabase.co/storage/v1/object/public/truyen/Hiep%20si%20song%20vi%20ngay%20hom%20nay/bia.png"
        assertEquals("Hiep si song vi ngay hom nay", ChapterRepository.extractComicFolder(fullUrl))
        assertEquals("Chainsaw Man", ChapterRepository.extractComicFolder("Chainsaw Man"))
    }

    @Test
    fun chapterRepository_parseChapterFolderNumbers_extractsSortedChapterNumbers() {
        val entries = listOf(
            "bia.png",
            "Hiep si song vi ngay hom nay.png",
            "chap 1",
            "Chap 12",
            "chap 2",
            "chapter 3",
            "4"
        )
        assertEquals(listOf(1, 2, 3, 4, 12), ChapterRepository.parseChapterFolderNumbers(entries))
    }

    @Test
    fun comicDto_toUiComic_mapsFieldsAndFallbackUrlsCorrectly() {
        val dto = ComicDto(
            id = 8,
            title = "Hiệp Sĩ Sống Vì Ngày Hôm Nay",
            likeCount = 33000,
            folder = "Hiep si song vi ngay hom nay",
            coverUrl = "",
            bannerUrl = ""
        )
        val ui = dto.toUiComic()
        assertEquals(8, ui.id)
        assertEquals("Hiệp Sĩ Sống Vì Ngày Hôm Nay", ui.title)
        assertEquals("+33k", ui.likes)
        assertTrue(ui.coverUrl.contains("Hiep%20si%20song%20vi%20ngay%20hom%20nay.png"))
        assertTrue(ui.bannerUrl.endsWith("/bia.png"))
    }

    @Test
    fun comicDto_toRecommendInfo_usesDefaultsWhenBlank() {
        val dto = ComicDto(id = 1, title = "DrawnRealm Special", author = "", groupName = "", description = "")
        val info = dto.toRecommendInfo()
        assertEquals("Đang cập nhật", info.author)
        assertEquals("Mirori Team", info.translator)
        assertTrue(info.description.contains("DrawnRealm Special"))
    }

    @Test
    fun chapterDto_toUiChapter_marksReadBookmarkedAndNewFlags() {
        val chap40 = ChapterDto(comicId = 8, chapterNumber = 40, publishedDate = "13-04-2025")
        val chap43 = ChapterDto(comicId = 8, chapterNumber = 43, publishedDate = "05-05-2025")

        val ui40 = chap40.toUiChapter(
            fallbackThumb = "https://example.com/cover.png",
            readChapters = setOf(39, 40),
            bookmarkedChapters = setOf(40),
            maxChapterNumber = 43
        )
        val ui43 = chap43.toUiChapter(
            fallbackThumb = "https://example.com/cover.png",
            readChapters = setOf(39, 40),
            bookmarkedChapters = setOf(40),
            maxChapterNumber = 43
        )

        assertTrue(ui40.isRead)
        assertTrue(ui40.isBookmarked)
        assertFalse(ui40.isNew)

        assertFalse(ui43.isRead)
        assertFalse(ui43.isBookmarked)
        assertTrue(ui43.isNew)
    }

    @Test
    fun commentDto_toUiComment_mapsLikeAndDislikeReactions() {
        val dto = CommentDto(
            id = 1,
            userName = "Trường Nhật",
            content = "Chương này rất cuốn!",
            likes = 340,
            dislikes = 3,
            replyCount = 4,
            createdAtText = "2025/05/08 03:03"
        )
        val likedUi = dto.toUiComment("LIKE")
        assertTrue(likedUi.isLiked)
        assertFalse(likedUi.isDisliked)

        val dislikedUi = dto.toUiComment("DISLIKE")
        assertFalse(dislikedUi.isLiked)
        assertTrue(dislikedUi.isDisliked)
    }

    @Test
    fun profileDto_toUserProfile_prefersFullNameFallbackToUsername() {
        val p1 = ProfileDto(username = "khanh_dev", fullName = "Tuấn Khánh", email = "khanh@vku.udn.vn")
        assertEquals("Tuấn Khánh", p1.toUserProfile().userName)

        val p2 = ProfileDto(username = "khanh_dev", fullName = "", email = "khanh@vku.udn.vn")
        assertEquals("khanh_dev", p2.toUserProfile().userName)
    }

    @Test
    fun genreDto_toComposeColor_parsesHexAndHandlesInvalidGracefully() {
        val valid = GenreDto(id = 1, name = "Phiêu lưu", colorHex = "#26CA41").toComposeColor()
        assertEquals(Color(0xFF26CA41), valid)

        val invalid = GenreDto(id = 2, name = "Lỗi mã màu", colorHex = "NOT_A_HEX").toComposeColor()
        assertEquals(Color(0xFF3D578D), invalid)
    }

    @Test
    fun comicRepository_calculateUpdatedRating_computesNewAndUpdatedUserVote() {
        // Điểm hiện tại 4.4 (10 lượt gốc) + thêm 1 lượt chấm 5 sao -> (44 + 5)/11 = 4.454 -> 4.5
        val firstVote = ComicRepository.calculateUpdatedRating(
            currentRating = 4.4,
            newStars = 5,
            previousUserStars = null,
            baseVotes = 10
        )
        assertEquals(4.5, firstVote, 0.001)

        // Người dùng đổi đánh giá từ 5 sao xuống 2 sao -> (4.5*10 - 5 + 2)/10 = 4.2
        val changedVote = ComicRepository.calculateUpdatedRating(
            currentRating = 4.5,
            newStars = 2,
            previousUserStars = 5,
            baseVotes = 10
        )
        assertEquals(4.2, changedVote, 0.001)
    }

    @Test
    fun offlineChapterRecord_toUiComic_mapsOfflineMetadata() {
        val record = OfflineChapterRecord(
            comicId = 8,
            chapterNumber = 43,
            comicTitle = "Hiệp Sĩ Sống Vì Ngày Hôm Nay",
            comicFolder = "Hiep si song vi ngay hom nay",
            coverUri = "file:///data/user/0/com.example.cuoi_ki/files/offline/comic_8/chap_43/cover.jpg",
            localPageUris = listOf("file:///page_001.jpg", "file:///page_002.jpg"),
            textContent = "Nội dung đọc offline",
            localAudioUri = "",
            downloadedAt = 1797195000000L
        )
        val uiComic = record.toUiComic()
        assertEquals(8, uiComic.id)
        assertEquals("Offline", uiComic.likes)
        assertTrue(uiComic.coverUrl.startsWith("file://"))
    }

    @Test
    fun jsonSerialization_decodesSupabaseSnakeCasePayloads() {
        val progressJson = """
            {
                "user_id": "11111111-2222-3333-4444-555555555555",
                "comic_id": 8,
                "last_chapter_number": 43,
                "read_chapters": [40, 41, 42, 43],
                "bookmarked_chapters": [43],
                "is_favorite": true,
                "is_following": true,
                "notify_on": true,
                "last_audio_pos_ms": 94500
            }
        """.trimIndent()

        val progress = json.decodeFromString<UserComicProgressDto>(progressJson)
        assertEquals(8, progress.comicId)
        assertEquals(43, progress.lastChapterNumber)
        assertEquals(94500L, progress.lastAudioPosMs)
        assertEquals(listOf(40, 41, 42, 43), progress.readChapters)

        val ratingJson = """{"user_id":"u1","comic_id":8,"stars":5}"""
        val rating = json.decodeFromString<ComicRatingDto>(ratingJson)
        assertEquals(5, rating.stars)
    }
}
