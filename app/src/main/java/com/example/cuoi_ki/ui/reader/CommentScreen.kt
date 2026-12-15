package com.example.cuoi_ki.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cuoi_ki.ui.components.AssetLinks
import com.example.cuoi_ki.ui.components.RemoteIcon
import com.example.cuoi_ki.ui.home.Comic
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ---------------- Model (sau này backend trả về đúng dạng này) ----------------

data class Comment(
    val id: Int,
    val userName: String,
    val createdAt: String,      // định dạng "yyyy/MM/dd HH:mm" (sắp xếp chuỗi = sắp xếp theo thời gian)
    val content: String,
    val replyCount: Int,
    val likes: Int,
    val dislikes: Int,
    val isLiked: Boolean = false,       // người dùng hiện tại đã thích
    val isDisliked: Boolean = false     // người dùng hiện tại đã không thích
)

enum class CommentSort(val label: String) {
    TOP("TOP"),
    NEWEST("MỚI NHẤT")
}

// ---------------- Dữ liệu mẫu (nhập tay, sau này thay bằng dữ liệu từ Supabase) ----------------

private fun commentOf(
    id: Int,
    userName: String,
    createdAt: String,
    content: String,
    replyCount: Int,
    likes: Int,
    dislikes: Int
) = Comment(id, userName, createdAt, content, replyCount, likes, dislikes)

val sampleComments = listOf(
    commentOf(
        1, "Trường Nhật", "2025/05/08 03:03",
        "này đang giai đoạn chuyển giao này, lần này qua là khả năng sẽ bớt chết đi khá nhiều, " +
                "main đến lúc gặp thg fapsu này chỉ gọi là mạnh hơn lính bth thôi chứ nhiều thứ còn yếu lắm",
        4, 340, 3
    ),
    commentOf(
        2, "Marcus", "2025/02/11 10:14",
        "mấy thằng thành viên còn mạnh hơn main nhiều nên tụi nó ngạc nhiên khi main còn sống 🤣",
        0, 18, 22
    ),
    commentOf(3, "Đậu đỏ", "2025/02/11 09:43", "hay hay hay", 0, 18, 2),
    commentOf(4, "B7hgviugg B7hg", "2025/02/11 08:00", "=)) đúng thật main rất điên nhất trong nhóm", 0, 56, 4),
    commentOf(5, "Mtuan Nguyen", "2025/02/10 21:30", "chương này vẽ đẹp quá, mong chương sau ra sớm", 1, 12, 0),
    commentOf(6, "Hoàng Long", "2025/02/10 18:05", "đoạn cuối hơi bị cuốn luôn", 0, 7, 1)
)

// ---------------- Màu ----------------

private val ScreenDark = Color(0xFF111827)
private val ScreenBlue = Color(0xFF3D578D)
private val DateGray = Color(0xFF8A94A6)
private val ActiveFill = Color(0xFF3D6BD8)
private val InputFill = Color(0xFF4A5C85)
private val SendFill = Color(0xFF5B6B8F)

private val BackgroundBrush = Brush.verticalGradient(
    0f to ScreenDark,
    0.34f to ScreenDark,
    1f to ScreenBlue
)

// ---------------- Link icon (tên tạm, bạn upload lên bucket icon rồi đổi sau) ----------------

private val ICON_THUMB_UP = AssetLinks.asset("ic_thumb_up.png")
private val ICON_THUMB_DOWN = AssetLinks.asset("ic_thumb_down.png")
private val ICON_MORE = AssetLinks.asset("ic_more.png")        // dấu ba chấm dọc
private val ICON_EMOJI = AssetLinks.asset("ic_emoji.png")
private val ICON_SEND = AssetLinks.asset("ic_send.png")

// ---------------- Bản bọc tạm: giữ dữ liệu mẫu trong bộ nhớ ----------------
// Khi làm backend: thay phần state ở đây bằng ViewModel / Supabase,
// còn CommentScreenContent bên dưới giữ nguyên.

@Composable
fun CommentScreen(
    comic: Comic,
    chapterNumber: Int,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var sort by rememberSaveable { mutableStateOf(CommentSort.TOP) }
    val comments = remember(comic.id, chapterNumber) {
        mutableStateListOf<Comment>().apply { addAll(sampleComments) }
    }

    fun update(id: Int, transform: (Comment) -> Comment) {
        val index = comments.indexOfFirst { it.id == id }
        if (index >= 0) comments[index] = transform(comments[index])
    }

    val sorted = when (sort) {
        CommentSort.TOP -> comments.sortedByDescending { it.likes }
        CommentSort.NEWEST -> comments.sortedByDescending { it.createdAt }
    }

    CommentScreenContent(
        comments = sorted,
        totalCount = comments.size,
        sort = sort,
        onSortChange = { sort = it },
        onBackClick = onBackClick,
        onSendComment = { text ->
            val now = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault()).format(Date())
            val newId = (comments.maxOfOrNull { it.id } ?: 0) + 1
            comments.add(0, Comment(newId, "Bạn", now, text, 0, 0, 0))
        },
        onLikeClick = { c ->
            update(c.id) {
                if (it.isLiked) {
                    it.copy(isLiked = false, likes = it.likes - 1)
                } else {
                    it.copy(
                        isLiked = true,
                        likes = it.likes + 1,
                        isDisliked = false,
                        dislikes = if (it.isDisliked) it.dislikes - 1 else it.dislikes
                    )
                }
            }
        },
        onDislikeClick = { c ->
            update(c.id) {
                if (it.isDisliked) {
                    it.copy(isDisliked = false, dislikes = it.dislikes - 1)
                } else {
                    it.copy(
                        isDisliked = true,
                        dislikes = it.dislikes + 1,
                        isLiked = false,
                        likes = if (it.isLiked) it.likes - 1 else it.likes
                    )
                }
            }
        },
        modifier = modifier
    )
}

// ---------------- Giao diện thuần (không giữ dữ liệu, backend dùng lại nguyên) ----------------

@Composable
fun CommentScreenContent(
    comments: List<Comment>,
    totalCount: Int,
    sort: CommentSort,
    onSortChange: (CommentSort) -> Unit,
    onBackClick: () -> Unit,
    onSendComment: (String) -> Unit,
    onLikeClick: (Comment) -> Unit,
    onDislikeClick: (Comment) -> Unit,
    modifier: Modifier = Modifier,
    replyingTo: Comment? = null,
    replies: List<Comment> = emptyList(),
    onCloseReplies: () -> Unit = {},
    onReplyClick: (Comment) -> Unit = {},
    onMoreClick: (Comment) -> Unit = {},
    onEmojiClick: () -> Unit = {}
) {
    var draft by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundBrush)
            // chặn chạm xuyên xuống màn đọc truyện phía dưới
            .pointerInput(Unit) { detectTapGestures { } }
            .statusBarsPadding()
    ) {
        // Thanh trên: quay lại + tiêu đề
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RemoteIcon(
                url = AssetLinks.BACK,
                size = 26.dp,
                modifier = Modifier
                    .padding(start = 20.dp)
                    .clickable(onClick = onBackClick),
                contentDescription = "Quay lại"
            )
            Spacer(modifier = Modifier.width(24.dp))
            Text(
                text = "PHẦN BÌNH LUẬN ($totalCount)",
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (replyingTo != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0A112C))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "PHẢN HỒI (${replies.size}) • @${replyingTo.userName}",
                    color = Color(0xFFFFE347),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Đóng phản hồi",
                    tint = Color.White,
                    modifier = Modifier
                        .size(20.dp)
                        .clickable(onClick = onCloseReplies)
                )
            }
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                item {
                    CommentItem(
                        comment = replyingTo,
                        onLikeClick = { onLikeClick(replyingTo) },
                        onDislikeClick = { onDislikeClick(replyingTo) },
                        onReplyClick = {},
                        onMoreClick = { onMoreClick(replyingTo) }
                    )
                }
                items(replies, key = { it.id }) { rep ->
                    Box(modifier = Modifier.padding(start = 24.dp)) {
                        CommentItem(
                            comment = rep,
                            onLikeClick = { onLikeClick(rep) },
                            onDislikeClick = { onDislikeClick(rep) },
                            onReplyClick = {},
                            onMoreClick = { onMoreClick(rep) }
                        )
                    }
                }
            }
        } else {
            SortTabs(selected = sort, onSelect = onSortChange)

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                items(comments, key = { it.id }) { comment ->
                    CommentItem(
                        comment = comment,
                        onLikeClick = { onLikeClick(comment) },
                        onDislikeClick = { onDislikeClick(comment) },
                        onReplyClick = { onReplyClick(comment) },
                        onMoreClick = { onMoreClick(comment) }
                    )
                }
            }
        }

        // Ô nhập bình luận
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0A112C))
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RemoteIcon(
                url = ICON_EMOJI,
                size = 32.dp,
                modifier = Modifier.clickable(onClick = onEmojiClick),
                contentDescription = "Biểu tượng cảm xúc"
            )

            Spacer(modifier = Modifier.width(12.dp))

            BasicTextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier.weight(1f),
                textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                cursorBrush = SolidColor(Color.White),
                maxLines = 4,
                decorationBox = { innerTextField ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(InputFill)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (draft.isEmpty()) {
                            Text(
                                text = "Để lại bình luận",
                                color = Color.White.copy(alpha = 0.7f),
                                fontSize = 14.sp
                            )
                        }
                        innerTextField()
                    }
                }
            )

            Spacer(modifier = Modifier.width(12.dp))

            val canSend = draft.isNotBlank()
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (canSend) SendFill else SendFill.copy(alpha = 0.5f))
                    .clickable(enabled = canSend) {
                        onSendComment(draft.trim())
                        draft = ""
                    },
                contentAlignment = Alignment.Center
            ) {
                RemoteIcon(url = ICON_SEND, size = 20.dp, contentDescription = "Gửi")
            }
        }
    }
}

// ---------------- Thanh tab TOP / MỚI NHẤT ----------------

@Composable
private fun SortTabs(
    selected: CommentSort,
    onSelect: (CommentSort) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth()) {
        CommentSort.entries.forEach { option ->
            val isSelected = option == selected
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onSelect(option) }
                    ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = option.label,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier.padding(vertical = 10.dp)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (isSelected) 2.dp else 1.dp)
                        .background(if (isSelected) Color.White else Color.White.copy(alpha = 0.6f))
                )
            }
        }
    }
}

// ---------------- Một bình luận ----------------

@Composable
private fun CommentItem(
    comment: Comment,
    onLikeClick: () -> Unit,
    onDislikeClick: () -> Unit,
    onReplyClick: () -> Unit,
    onMoreClick: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = comment.userName,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = comment.createdAt,
                        color = DateGray,
                        fontSize = 11.sp
                    )
                }
                RemoteIcon(
                    url = ICON_MORE,
                    size = 20.dp,
                    modifier = Modifier.clickable(onClick = onMoreClick),
                    contentDescription = "Tùy chọn"
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = comment.content,
                color = Color.White,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                ActionChip(onClick = onReplyClick) {
                    Text(
                        text = "Phản hồi (${comment.replyCount})",
                        color = Color.White,
                        fontSize = 12.sp
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                ActionChip(onClick = onLikeClick, active = comment.isLiked) {
                    RemoteIcon(url = ICON_THUMB_UP, size = 16.dp, contentDescription = "Thích")
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = comment.likes.toString(), color = Color.White, fontSize = 12.sp)
                }

                Spacer(modifier = Modifier.width(8.dp))

                ActionChip(onClick = onDislikeClick, active = comment.isDisliked) {
                    RemoteIcon(url = ICON_THUMB_DOWN, size = 16.dp, contentDescription = "Không thích")
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = comment.dislikes.toString(), color = Color.White, fontSize = 12.sp)
                }
            }
        }

        // Đường kẻ ngăn giữa các bình luận
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color.White.copy(alpha = 0.25f))
        )
    }
}

/** Nút viền trắng bo góc (Phản hồi / Thích / Không thích). `active` = đang được chọn. */
@Composable
private fun ActionChip(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(if (active) ActiveFill.copy(alpha = 0.55f) else Color.Transparent)
            .border(1.dp, Color.White, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        content()
    }
}