package com.example.cuoi_ki.data.repository

import com.example.cuoi_ki.data.SupabaseClientProvider
import com.example.cuoi_ki.data.model.*
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Date
import java.util.Locale

class ComicRepository {
    private val client = SupabaseClientProvider.client

    // =========================================================================
    // 1. TRUYỆN, THỂ LOẠI & NHÓM DỊCH
    // =========================================================================

    suspend fun getAllComics(): List<ComicDto> {
        return client.from("comics")
            .select { order("id", Order.ASCENDING) }
            .decodeList<ComicDto>()
    }

    suspend fun getAllGenres(): List<GenreDto> {
        return client.from("genres")
            .select { order("id", Order.ASCENDING) }
            .decodeList<GenreDto>()
    }

    suspend fun getAllGroups(): List<TranslatorGroupDto> {
        return client.from("translator_groups")
            .select { order("id", Order.ASCENDING) }
            .decodeList<TranslatorGroupDto>()
    }

    suspend fun getChaptersForComic(comicId: Int): List<ChapterDto> {
        return client.from("chapters")
            .select {
                filter { eq("comic_id", comicId) }
                order("chapter_number", Order.DESCENDING)
            }
            .decodeList<ChapterDto>()
    }

    /**
     * Lưu cache danh sách URL ảnh của chương sau lần mở đầu tiên để các lần sau mở tức thì
     */
    suspend fun cacheChapterPageUrls(comicId: Int, chapterNumber: Int, urls: List<String>) {
        if (urls.isEmpty()) return
        runCatching {
            client.from("chapters").update(
                { set("page_urls", urls) }
            ) {
                filter {
                    eq("comic_id", comicId)
                    eq("chapter_number", chapterNumber)
                }
            }
        }
    }

    // =========================================================================
    // 2. TIẾN ĐỘ ĐỌC / NGHE, BOOKMARK, YÊU THÍCH, THEO DÕI & CHUÔNG THÔNG BÁO
    // =========================================================================

    suspend fun getUserProgressList(userId: String): List<UserComicProgressDto> {
        return client.from("user_comic_progress")
            .select {
                filter { eq("user_id", userId) }
                order("last_read_at", Order.DESCENDING)
            }
            .decodeList<UserComicProgressDto>()
    }

    suspend fun markChapterRead(
        userId: String,
        comicId: Int,
        chapterNumber: Int,
        existing: UserComicProgressDto?
    ): UserComicProgressDto {
        val updatedRead = ((existing?.readChapters ?: emptyList()) + chapterNumber).distinct().sorted()
        val dto = (existing ?: UserComicProgressDto(userId = userId, comicId = comicId)).copy(
            lastChapterNumber = chapterNumber,
            readChapters = updatedRead,
            lastReadAt = Instant.now().toString()
        )
        client.from("user_comic_progress").upsert(dto)
        return dto
    }

    suspend fun toggleChapterBookmark(
        userId: String,
        comicId: Int,
        chapterNumber: Int,
        existing: UserComicProgressDto?
    ): UserComicProgressDto {
        val currentSet = (existing?.bookmarkedChapters ?: emptyList()).toMutableSet()
        if (!currentSet.add(chapterNumber)) {
            currentSet.remove(chapterNumber)
        }
        val dto = (existing ?: UserComicProgressDto(userId = userId, comicId = comicId)).copy(
            bookmarkedChapters = currentSet.sorted(),
            lastReadAt = existing?.lastReadAt ?: Instant.now().toString()
        )
        client.from("user_comic_progress").upsert(dto)
        return dto
    }

    suspend fun toggleComicFavoriteAndFollow(
        userId: String,
        comicId: Int,
        existing: UserComicProgressDto?
    ): UserComicProgressDto {
        val nextFav = !(existing?.isFavorite ?: false)
        val dto = (existing ?: UserComicProgressDto(userId = userId, comicId = comicId)).copy(
            isFavorite = nextFav,
            isFollowing = if (nextFav) true else (existing?.isFollowing ?: false),
            lastReadAt = existing?.lastReadAt ?: Instant.now().toString()
        )
        client.from("user_comic_progress").upsert(dto)
        return dto
    }

    suspend fun toggleComicNotify(
        userId: String,
        comicId: Int,
        existing: UserComicProgressDto
    ): UserComicProgressDto {
        val dto = existing.copy(notifyOn = !existing.notifyOn)
        client.from("user_comic_progress").upsert(dto)
        return dto
    }

    suspend fun saveAudioPosition(
        userId: String,
        comicId: Int,
        chapterNumber: Int,
        positionMs: Long,
        existing: UserComicProgressDto?
    ): UserComicProgressDto {
        val dto = (existing ?: UserComicProgressDto(userId = userId, comicId = comicId)).copy(
            lastChapterNumber = chapterNumber,
            lastAudioPosMs = positionMs.coerceAtLeast(0L),
            lastReadAt = Instant.now().toString()
        )
        runCatching { client.from("user_comic_progress").upsert(dto) }
        return dto
    }

    /**
     * Tự động tăng lượt xem (view_count) khi người dùng mở truyện đọc -> cập nhật bảng xếp hạng Thịnh hành
     */
    suspend fun incrementComicView(comic: ComicDto): ComicDto {
        val nextViews = comic.viewCount + 1
        runCatching {
            client.from("comics").update({ set("view_count", nextViews) }) {
                filter { eq("id", comic.id) }
            }
        }
        return comic.copy(viewCount = nextViews)
    }

    /**
     * Lấy danh sách đánh giá sao (1..5) của người dùng hiện tại (trả về rỗng an toàn nếu bảng comic_ratings đang chờ duyệt tạo)
     */
    suspend fun getUserComicRatings(userId: String): Map<Int, Int> {
        return runCatching {
            client.from("comic_ratings")
                .select { filter { eq("user_id", userId) } }
                .decodeList<ComicRatingDto>()
                .associate { it.comicId to it.stars }
        }.getOrDefault(emptyMap())
    }

    /**
     * Gửi đánh giá 1..5 sao cho bộ truyện -> lưu vào comic_ratings (nếu đã kích hoạt) & tính điểm trung bình mới trên bảng comics
     */
    suspend fun submitComicRating(
        userId: String,
        comic: ComicDto,
        stars: Int,
        previousUserStars: Int?
    ): Double {
        val cleanStars = stars.coerceIn(1, 5)
        val ratingRows = runCatching {
            client.from("comic_ratings").upsert(
                ComicRatingDto(
                    userId = userId,
                    comicId = comic.id,
                    stars = cleanStars,
                    updatedAt = Instant.now().toString()
                )
            )
            client.from("comic_ratings")
                .select { filter { eq("comic_id", comic.id) } }
                .decodeList<ComicRatingDto>()
        }.getOrNull()

        val rawAvg = if (!ratingRows.isNullOrEmpty()) {
            // Kết hợp điểm gốc ban đầu (trọng số 5 lượt) với các lượt chấm thực tế để điểm chuyển mượt, tự nhiên
            val sumReal = ratingRows.sumOf { it.stars }.toDouble()
            (comic.rating * 5.0 + sumReal) / (5 + ratingRows.size).toDouble()
        } else {
            calculateUpdatedRating(comic.rating, cleanStars, previousUserStars)
        }
        val rounded = kotlin.math.round(rawAvg.coerceIn(1.0, 5.0) * 10.0) / 10.0

        runCatching {
            client.from("comics").update({ set("rating", rounded) }) {
                filter { eq("id", comic.id) }
            }
        }
        return rounded
    }

    /**
     * Kiểm tra trực tiếp số lượt tim (like_count) mới nhất của truyện từ CSDL Supabase
     */
    suspend fun fetchComicLikeCountFromDb(comicId: Int): Int? {
        return runCatching {
            client.from("comics")
                .select { filter { eq("id", comicId) } }
                .decodeList<ComicDto>()
                .firstOrNull()
                ?.likeCount
        }.getOrNull()
    }

    /**
     * Thả tim / Bỏ tim ở màn Chi tiết truyện -> cập nhật trực tiếp cột like_count trong CSDL và đọc lại giá trị chuẩn từ CSDL
     */
    suspend fun toggleComicLikeInDb(comic: ComicDto, delta: Int): Int {
        val currentDbLikes = fetchComicLikeCountFromDb(comic.id) ?: comic.likeCount
        val nextLikes = (currentDbLikes + delta).coerceAtLeast(0)
        runCatching {
            client.from("comics").update({ set("like_count", nextLikes) }) {
                filter { eq("id", comic.id) }
            }
        }
        return fetchComicLikeCountFromDb(comic.id) ?: nextLikes
    }

    /**
     * Thả tim / Bỏ tim ở màn Đọc chương -> cập nhật cả bảng chapters & bảng comics trong CSDL rồi trả về số tim chuẩn từ CSDL
     */
    suspend fun toggleChapterLike(
        comic: ComicDto,
        chapter: ChapterDto?,
        chapterNumber: Int,
        delta: Int
    ): Pair<Int, Int> {
        val currentComicLikes = fetchComicLikeCountFromDb(comic.id) ?: comic.likeCount
        val newComicLikes = (currentComicLikes + delta).coerceAtLeast(0)

        val currentChapLikes = chapter?.likeCount ?: currentComicLikes
        val newChapLikes = (currentChapLikes + delta).coerceAtLeast(0)

        runCatching {
            if (chapter != null && chapter.id > 0) {
                client.from("chapters").update({ set("like_count", newChapLikes) }) {
                    filter { eq("id", chapter.id) }
                }
            } else {
                client.from("chapters").update({ set("like_count", newChapLikes) }) {
                    filter {
                        eq("comic_id", comic.id)
                        eq("chapter_number", chapterNumber)
                    }
                }
            }
            client.from("comics").update({ set("like_count", newComicLikes) }) {
                filter { eq("id", comic.id) }
            }
        }
        val verifiedComicLikes = fetchComicLikeCountFromDb(comic.id) ?: newComicLikes
        return verifiedComicLikes to newChapLikes
    }

    /**
     * Đồng bộ tổng số chương thực tế dò được từ các thư mục "chap <số>" trên Storage về cột total_chapters trong CSDL
     */
    suspend fun syncDetectedChapterCountToDb(comicId: Int, maxChapterNumber: Int) {
        if (maxChapterNumber <= 0) return
        runCatching {
            client.from("comics").update({ set("total_chapters", maxChapterNumber) }) {
                filter { eq("id", comicId) }
            }
        }
    }

    // =========================================================================
    // 3. THEO DÕI & THÍCH NHÓM DỊCH
    // =========================================================================

    suspend fun getUserGroupFollows(userId: String): List<UserGroupFollowDto> {
        return client.from("user_group_follows")
            .select { filter { eq("user_id", userId) } }
            .decodeList<UserGroupFollowDto>()
    }

    suspend fun toggleFollowGroup(
        userId: String,
        group: TranslatorGroupDto,
        existing: UserGroupFollowDto?
    ): Pair<UserGroupFollowDto, TranslatorGroupDto> {
        val nextFollow = !(existing?.isFollowing ?: false)
        val dto = UserGroupFollowDto(
            userId = userId,
            groupId = group.id,
            isFollowing = nextFollow,
            isLiked = existing?.isLiked ?: false
        )
        client.from("user_group_follows").upsert(dto)

        val nextCount = (group.followerCount + if (nextFollow) 1 else -1).coerceAtLeast(0)
        runCatching {
            client.from("translator_groups").update({ set("follower_count", nextCount) }) {
                filter { eq("id", group.id) }
            }
        }
        return dto to group.copy(followerCount = nextCount)
    }

    suspend fun toggleLikeGroup(
        userId: String,
        group: TranslatorGroupDto,
        existing: UserGroupFollowDto?
    ): Pair<UserGroupFollowDto, TranslatorGroupDto> {
        val nextLiked = !(existing?.isLiked ?: false)
        val dto = UserGroupFollowDto(
            userId = userId,
            groupId = group.id,
            isFollowing = existing?.isFollowing ?: false,
            isLiked = nextLiked
        )
        client.from("user_group_follows").upsert(dto)

        val nextCount = (group.likeCount + if (nextLiked) 1 else -1).coerceAtLeast(0)
        runCatching {
            client.from("translator_groups").update({ set("like_count", nextCount) }) {
                filter { eq("id", group.id) }
            }
        }
        return dto to group.copy(likeCount = nextCount)
    }

    // =========================================================================
    // 4. BÌNH LUẬN 2 CẤP & LIKE / DISLIKE
    // =========================================================================

    suspend fun getCommentsForChapter(comicId: Int, chapterNumber: Int): List<CommentDto> {
        return client.from("comments")
            .select {
                filter {
                    eq("comic_id", comicId)
                    eq("chapter_number", chapterNumber)
                }
                order("id", Order.DESCENDING)
            }
            .decodeList<CommentDto>()
    }

    suspend fun getUserCommentReactions(userId: String): Map<Int, String> {
        return client.from("comment_reactions")
            .select { filter { eq("user_id", userId) } }
            .decodeList<CommentReactionDto>()
            .associate { it.commentId to it.reaction }
    }

    suspend fun postComment(
        comicId: Int,
        chapterNumber: Int,
        userId: String,
        userName: String,
        content: String,
        parentComment: CommentDto? = null
    ): CommentDto {
        val nowStr = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault()).format(Date())
        val insertDto = CommentInsertDto(
            comicId = comicId,
            chapterNumber = chapterNumber,
            userId = userId,
            userName = userName,
            parentId = parentComment?.id,
            content = content.trim(),
            createdAtText = nowStr
        )
        val inserted = client.from("comments")
            .insert(insertDto) { select() }
            .decodeSingle<CommentDto>()

        if (parentComment != null) {
            runCatching {
                client.from("comments")
                    .update({ set("reply_count", parentComment.replyCount + 1) }) {
                        filter { eq("id", parentComment.id) }
                    }
            }
        }
        return inserted
    }

    suspend fun reactToComment(
        userId: String,
        comment: CommentDto,
        currentReaction: String?,
        targetReaction: String // "LIKE" hoặc "DISLIKE"
    ): Pair<CommentDto, String?> {
        var newLikes = comment.likes
        var newDislikes = comment.dislikes
        val nextReaction: String?

        if (currentReaction == targetReaction) {
            // Bấm lại nút đang chọn -> Bỏ chọn
            nextReaction = null
            if (targetReaction == "LIKE") newLikes = (newLikes - 1).coerceAtLeast(0)
            else newDislikes = (newDislikes - 1).coerceAtLeast(0)

            client.from("comment_reactions").delete {
                filter {
                    eq("user_id", userId)
                    eq("comment_id", comment.id)
                }
            }
        } else {
            nextReaction = targetReaction
            if (targetReaction == "LIKE") {
                newLikes += 1
                if (currentReaction == "DISLIKE") newDislikes = (newDislikes - 1).coerceAtLeast(0)
            } else {
                newDislikes += 1
                if (currentReaction == "LIKE") newLikes = (newLikes - 1).coerceAtLeast(0)
            }
            client.from("comment_reactions").upsert(
                CommentReactionDto(userId = userId, commentId = comment.id, reaction = targetReaction)
            )
        }

        client.from("comments").update(
            {
                set("likes", newLikes)
                set("dislikes", newDislikes)
            }
        ) {
            filter { eq("id", comment.id) }
        }

        return comment.copy(likes = newLikes, dislikes = newDislikes) to nextReaction
    }

    // =========================================================================
    // 5. QUẢN TRỊ ADMIN (CRUD USERS, COMICS, CHAPTERS, COMMENTS)
    // =========================================================================

    suspend fun adminGetAllProfiles(): List<ProfileDto> {
        return client.from("profiles")
            .select { order("created_at", Order.DESCENDING) }
            .decodeList<ProfileDto>()
    }

    suspend fun adminToggleUserRole(profile: ProfileDto): ProfileDto {
        val nextRole = if (profile.role == "ADMIN") "USER" else "ADMIN"
        client.from("profiles").update({ set("role", nextRole) }) {
            filter { eq("id", profile.id) }
        }
        return profile.copy(role = nextRole)
    }

    suspend fun adminDeleteProfile(profileId: String) {
        client.from("profiles").delete { filter { eq("id", profileId) } }
    }

    suspend fun adminCreateComic(insertDto: ComicInsertDto): ComicDto {
        return client.from("comics")
            .insert(insertDto) { select() }
            .decodeSingle<ComicDto>()
    }

    suspend fun adminUpdateComic(comicId: Int, title: String, author: String, description: String) {
        client.from("comics").update(
            {
                set("title", title.trim())
                set("author", author.trim())
                set("description", description.trim())
            }
        ) {
            filter { eq("id", comicId) }
        }
    }

    suspend fun adminUpdateComicFull(
        comicId: Int,
        title: String,
        author: String,
        description: String,
        status: String,
        isHeroBanner: Boolean,
        coverUrl: String
    ) {
        client.from("comics").update(
            {
                set("title", title.trim())
                set("author", author.trim())
                set("description", description.trim())
                set("status", if (status == "COMPLETED") "COMPLETED" else "ONGOING")
                set("is_hero_banner", isHeroBanner)
                if (coverUrl.isNotBlank()) {
                    set("cover_url", coverUrl.trim())
                }
                set("updated_at", Instant.now().toString())
            }
        ) {
            filter { eq("id", comicId) }
        }
    }

    suspend fun adminDeleteComic(comicId: Int) {
        client.from("comics").delete { filter { eq("id", comicId) } }
    }

    suspend fun adminAddChapter(insertDto: ChapterInsertDto): ChapterDto {
        val created = client.from("chapters")
            .insert(insertDto) { select() }
            .decodeSingle<ChapterDto>()
        runCatching {
            val allChaps = getChaptersForComic(insertDto.comicId)
            val maxChap = allChaps.maxOfOrNull { it.chapterNumber } ?: insertDto.chapterNumber
            client.from("comics").update(
                {
                    set("total_chapters", maxChap)
                    set("updated_at", Instant.now().toString())
                }
            ) {
                filter { eq("id", insertDto.comicId) }
            }
        }
        return created
    }

    suspend fun adminUpdateChapter(
        comicId: Int,
        chapterNumber: Int,
        textContent: String,
        audioUrl: String
    ) {
        client.from("chapters").update(
            {
                set("title", "Chương $chapterNumber")
                set("text_content", textContent.trim())
                set("audio_url", audioUrl.trim())
            }
        ) {
            filter {
                eq("comic_id", comicId)
                eq("chapter_number", chapterNumber)
            }
        }
    }

    suspend fun adminDeleteChapter(comicId: Int, chapterNumber: Int) {
        client.from("chapters").delete {
            filter {
                eq("comic_id", comicId)
                eq("chapter_number", chapterNumber)
            }
        }
    }

    suspend fun adminGetAllComments(): List<CommentDto> {
        return client.from("comments")
            .select { order("id", Order.DESCENDING) }
            .decodeList<CommentDto>()
    }

    suspend fun adminDeleteComment(commentId: Int) {
        client.from("comments").delete { filter { eq("id", commentId) } }
    }

    // =========================================================================
    // HELPER ĐỊNH DẠNG THỜI GIAN CHO THƯ VIỆN ("Đã đọc 1 ngày trước"...)
    // =========================================================================

    fun formatRelativeTime(isoTimestamp: String?, prefix: String): String {
        if (isoTimestamp.isNullOrBlank()) return "$prefix vừa xong"
        return try {
            val past = Instant.parse(isoTimestamp)
            val now = Instant.now()
            val mins = ChronoUnit.MINUTES.between(past, now).coerceAtLeast(0)
            val hours = ChronoUnit.HOURS.between(past, now)
            val days = ChronoUnit.DAYS.between(past, now)
            when {
                mins < 1 -> "$prefix vừa xong"
                mins < 60 -> "$prefix $mins phút trước"
                hours < 24 -> "$prefix $hours giờ trước"
                days < 7 -> "$prefix $days ngày trước"
                days < 30 -> "$prefix ${days / 7} tuần trước"
                else -> "$prefix ${days / 30} tháng trước"
            }
        } catch (_: Exception) {
            "$prefix gần đây"
        }
    }

    companion object {
        fun calculateUpdatedRating(
            currentRating: Double,
            newStars: Int,
            previousUserStars: Int?,
            baseVotes: Int = 10
        ): Double {
            val clamped = newStars.coerceIn(1, 5)
            val raw = if (previousUserStars != null) {
                ((currentRating * baseVotes) - previousUserStars + clamped) / baseVotes.toDouble()
            } else {
                ((currentRating * baseVotes) + clamped) / (baseVotes + 1).toDouble()
            }
            return kotlin.math.round(raw.coerceIn(1.0, 5.0) * 10.0) / 10.0
        }
    }
}
