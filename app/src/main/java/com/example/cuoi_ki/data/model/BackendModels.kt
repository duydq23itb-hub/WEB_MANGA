package com.example.cuoi_ki.data.model

import androidx.compose.ui.graphics.Color
import com.example.cuoi_ki.ui.components.AssetLinks
import com.example.cuoi_ki.ui.detail.Chapter
import com.example.cuoi_ki.ui.detail.formatCount
import com.example.cuoi_ki.ui.home.Comic
import com.example.cuoi_ki.ui.home.RecommendInfo
import com.example.cuoi_ki.ui.profile.UserProfile
import com.example.cuoi_ki.ui.reader.Comment
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ProfileDto(
    val id: String = "",
    val username: String = "",
    @SerialName("full_name") val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val bio: String = "",
    val about: String = "",
    @SerialName("avatar_url") val avatarUrl: String = "",
    val role: String = "USER"
) {
    fun toUserProfile(): UserProfile = UserProfile(
        userName = fullName.ifBlank { username },
        phone = phone,
        email = email,
        bio = bio,
        about = about,
        avatarUrl = avatarUrl
    )
}

@Serializable
data class TranslatorGroupDto(
    val id: Int = 0,
    val name: String = "",
    val specialty: String = "",
    val description: String = "",
    @SerialName("avatar_url") val avatarUrl: String = "",
    @SerialName("banner_url") val bannerUrl: String = "",
    @SerialName("follower_count") val followerCount: Int = 0,
    @SerialName("like_count") val likeCount: Int = 0
)

@Serializable
data class GenreDto(
    val id: Int = 0,
    val name: String = "",
    @SerialName("color_hex") val colorHex: String = "#3D578D"
) {
    fun toComposeColor(): Color {
        val clean = colorHex.trim().removePrefix("#")
        val argb = runCatching {
            when (clean.length) {
                6 -> 0xFF000000L or clean.toLong(16)
                8 -> clean.toLong(16)
                else -> 0xFF3D578DL
            }
        }.getOrDefault(0xFF3D578DL)
        return Color(argb)
    }
}

@Serializable
data class ComicDto(
    val id: Int = 0,
    val title: String = "",
    val author: String = "",
    @SerialName("group_id") val groupId: Int? = null,
    @SerialName("group_name") val groupName: String = "Mirori Team",
    val description: String = "",
    val folder: String = "",
    @SerialName("cover_url") val coverUrl: String = "",
    @SerialName("banner_url") val bannerUrl: String = "",
    val genres: List<String> = emptyList(),
    val status: String = "ONGOING",
    val rating: Double = 4.5,
    @SerialName("like_count") val likeCount: Int = 0,
    @SerialName("view_count") val viewCount: Int = 0,
    @SerialName("total_chapters") val totalChapters: Int = 1,
    @SerialName("is_hero_banner") val isHeroBanner: Boolean = false,
    @SerialName("is_recommended") val isRecommended: Boolean = true,
    @SerialName("updated_at") val updatedAt: String? = null
) {
    fun toUiComic(): Comic {
        val encodedFolder = folder.replace(" ", "%20")
        val resolvedCover = coverUrl.ifBlank {
            runCatching { AssetLinks.comic("$folder/$folder.png") }
                .getOrNull()
                ?.takeUnless { it.endsWith("null") }
                ?: "https://fcohsizpvtutziwiflub.supabase.co/storage/v1/object/public/truyen/$encodedFolder/$encodedFolder.png"
        }
        val resolvedBanner = bannerUrl.ifBlank {
            runCatching { AssetLinks.comic("$folder/bia.png") }
                .getOrNull()
                ?.takeUnless { it.endsWith("null") }
                ?: "https://fcohsizpvtutziwiflub.supabase.co/storage/v1/object/public/truyen/$encodedFolder/bia.png"
        }
        return Comic(
            id = id,
            title = title,
            likes = "+${formatCount(likeCount)}",
            coverUrl = resolvedCover,
            bannerUrl = resolvedBanner,
            folder = folder
        )
    }

    fun toRecommendInfo(): RecommendInfo = RecommendInfo(
        author = author.ifBlank { "Đang cập nhật" },
        translator = groupName.ifBlank { "Mirori Team" },
        description = description.ifBlank {
            "“$title” là tác phẩm hấp dẫn đang được yêu thích trên DrawnRealm."
        }
    )
}

@Serializable
data class ComicInsertDto(
    val title: String,
    val author: String,
    @SerialName("group_id") val groupId: Int? = 2,
    @SerialName("group_name") val groupName: String = "Mirori Team",
    val description: String = "",
    val folder: String,
    @SerialName("cover_url") val coverUrl: String = "",
    @SerialName("banner_url") val bannerUrl: String = "",
    val genres: List<String> = listOf("Phiêu lưu", "Hành động"),
    val status: String = "ONGOING",
    @SerialName("total_chapters") val totalChapters: Int = 1,
    @SerialName("is_hero_banner") val isHeroBanner: Boolean = false,
    @SerialName("is_recommended") val isRecommended: Boolean = true
)

@Serializable
data class ChapterDto(
    val id: Int = 0,
    @SerialName("comic_id") val comicId: Int = 0,
    @SerialName("chapter_number") val chapterNumber: Int = 1,
    val title: String = "",
    @SerialName("thumb_url") val thumbUrl: String = "",
    @SerialName("page_urls") val pageUrls: List<String> = emptyList(),
    @SerialName("text_content") val textContent: String = "",
    @SerialName("audio_url") val audioUrl: String = "",
    @SerialName("like_count") val likeCount: Int = 0,
    @SerialName("comment_count") val commentCount: Int = 0,
    @SerialName("published_date") val publishedDate: String = "05-05-2025"
) {
    fun toUiChapter(
        fallbackThumb: String,
        readChapters: Set<Int>,
        bookmarkedChapters: Set<Int>,
        maxChapterNumber: Int
    ): Chapter = Chapter(
        number = chapterNumber,
        date = publishedDate,
        thumbUrl = thumbUrl.ifBlank { fallbackThumb },
        isRead = chapterNumber in readChapters,
        isBookmarked = chapterNumber in bookmarkedChapters,
        isNew = chapterNumber == maxChapterNumber
    )
}

@Serializable
data class ChapterInsertDto(
    @SerialName("comic_id") val comicId: Int,
    @SerialName("chapter_number") val chapterNumber: Int,
    val title: String,
    @SerialName("thumb_url") val thumbUrl: String = "",
    @SerialName("text_content") val textContent: String = "",
    @SerialName("audio_url") val audioUrl: String = "",
    @SerialName("published_date") val publishedDate: String = "14-12-2026"
)

@Serializable
data class UserComicProgressDto(
    @SerialName("user_id") val userId: String,
    @SerialName("comic_id") val comicId: Int,
    @SerialName("last_chapter_number") val lastChapterNumber: Int = 1,
    @SerialName("read_chapters") val readChapters: List<Int> = emptyList(),
    @SerialName("bookmarked_chapters") val bookmarkedChapters: List<Int> = emptyList(),
    @SerialName("is_favorite") val isFavorite: Boolean = false,
    @SerialName("is_following") val isFollowing: Boolean = false,
    @SerialName("notify_on") val notifyOn: Boolean = true,
    @SerialName("last_audio_pos_ms") val lastAudioPosMs: Long = 0L,
    @SerialName("last_read_at") val lastReadAt: String? = null
)

@Serializable
data class UserGroupFollowDto(
    @SerialName("user_id") val userId: String,
    @SerialName("group_id") val groupId: Int,
    @SerialName("is_following") val isFollowing: Boolean = false,
    @SerialName("is_liked") val isLiked: Boolean = false
)

@Serializable
data class CommentDto(
    val id: Int = 0,
    @SerialName("comic_id") val comicId: Int = 0,
    @SerialName("chapter_number") val chapterNumber: Int = 1,
    @SerialName("user_id") val userId: String? = null,
    @SerialName("user_name") val userName: String = "",
    @SerialName("parent_id") val parentId: Int? = null,
    val content: String = "",
    val likes: Int = 0,
    val dislikes: Int = 0,
    @SerialName("reply_count") val replyCount: Int = 0,
    @SerialName("created_at_text") val createdAtText: String = ""
) {
    fun toUiComment(userReaction: String?): Comment = Comment(
        id = id,
        userName = userName,
        createdAt = createdAtText,
        content = content,
        replyCount = replyCount,
        likes = likes,
        dislikes = dislikes,
        isLiked = userReaction == "LIKE",
        isDisliked = userReaction == "DISLIKE"
    )
}

@Serializable
data class CommentInsertDto(
    @SerialName("comic_id") val comicId: Int,
    @SerialName("chapter_number") val chapterNumber: Int,
    @SerialName("user_id") val userId: String,
    @SerialName("user_name") val userName: String,
    @SerialName("parent_id") val parentId: Int? = null,
    val content: String,
    @SerialName("created_at_text") val createdAtText: String
)

@Serializable
data class CommentReactionDto(
    @SerialName("user_id") val userId: String,
    @SerialName("comment_id") val commentId: Int,
    val reaction: String
)

@Serializable
data class ComicRatingDto(
    @SerialName("user_id") val userId: String,
    @SerialName("comic_id") val comicId: Int,
    val stars: Int,
    @SerialName("updated_at") val updatedAt: String? = null
)
