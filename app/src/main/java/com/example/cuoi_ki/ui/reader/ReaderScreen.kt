package com.example.cuoi_ki.ui.reader

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.SubcomposeAsyncImage
import com.example.cuoi_ki.ui.components.AssetLinks
import com.example.cuoi_ki.ui.components.RemoteIcon
import com.example.cuoi_ki.ui.home.Comic
import kotlinx.coroutines.CancellationException

// ---------------- Link icon (tên tạm, bạn upload lên bucket icon rồi đổi sau) ----------------

private val ICON_MENU = AssetLinks.asset("ic_menu.png")
private val ICON_HEART_OUTLINE = AssetLinks.asset("ic_heart_outline.png")
private val ICON_HEART_RED = AssetLinks.asset("ic_heart_red.png")
private val ICON_COMMENT = AssetLinks.asset("ic_comment.png")
private val ICON_TRIANGLE_LEFT = AssetLinks.asset("ic_triangle_left.png")   // ◀ sẽ được xoay 180° cho nút sau

// TODO: lấy từ dữ liệu thật
private const val SAMPLE_LIKES = "34.3K"
private const val SAMPLE_COMMENTS = "500"

private val ScreenDark = Color(0xFF111827)
private val ScreenBlue = Color(0xFF3D578D)
private val Navy = Color(0xFF0A112C)
private val HeartRed = Color(0xFFFF3B30)

private val BackgroundBrush = Brush.verticalGradient(
    0f to ScreenDark,
    0.34f to ScreenDark,
    1f to ScreenBlue
)

private sealed interface PagesState {
    object Loading : PagesState
    object Error : PagesState
    object Empty : PagesState
    class Success(val urls: List<String>) : PagesState
}

@Composable
fun ReaderScreen(
    comic: Comic,
    chapterNumber: Int,
    hasPrev: Boolean,
    hasNext: Boolean,
    onBackClick: () -> Unit,
    onPrevClick: () -> Unit,
    onNextClick: () -> Unit,
    modifier: Modifier = Modifier,
    likeCountText: String = SAMPLE_LIKES,
    commentCountText: String = SAMPLE_COMMENTS,
    isLikedExternal: Boolean? = null,
    cachedPageUrls: List<String> = emptyList(),
    textContent: String = "",
    isAudioPlaying: Boolean = false,
    onToggleLike: (() -> Unit)? = null,
    onListenClick: (() -> Unit)? = null,
    onPagesDiscovered: (List<String>) -> Unit = {},
    onMenuClick: () -> Unit = {},
    onCommentClick: () -> Unit = {}
) {
    var reloadKey by remember { mutableIntStateOf(0) }
    var state by remember(comic.folder, chapterNumber) { mutableStateOf<PagesState>(PagesState.Loading) }
    var localLiked by rememberSaveable(comic.id, chapterNumber) { mutableStateOf(false) }
    val liked = isLikedExternal ?: localLiked

    // Tải danh sách ảnh (ưu tiên cache từ Supabase DB, nếu chưa có thì dò từ Storage và lưu lại cache)
    LaunchedEffect(comic.folder, chapterNumber, reloadKey, cachedPageUrls) {
        if (cachedPageUrls.isNotEmpty()) {
            state = PagesState.Success(cachedPageUrls)
            return@LaunchedEffect
        }
        state = PagesState.Loading
        state = try {
            val urls = ChapterRepository.listPageUrls(comic.folder, chapterNumber)
            if (urls.isEmpty()) {
                PagesState.Empty
            } else {
                onPagesDiscovered(urls)
                PagesState.Success(urls)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Reader", "Load chương lỗi", e)
            PagesState.Error
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundBrush)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Thanh trên: nút quay lại + nút menu ở giữa
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                RemoteIcon(
                    url = AssetLinks.BACK,
                    size = 26.dp,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 20.dp)
                        .clickable(onClick = onBackClick),
                    contentDescription = "Quay lại"
                )
                RemoteIcon(
                    url = ICON_MENU,
                    size = 26.dp,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .clickable(onClick = onMenuClick),
                    contentDescription = "Menu"
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (val s = state) {
                    PagesState.Loading -> CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = Color.White
                    )

                    PagesState.Empty -> {
                        if (textContent.isNotBlank()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 22.dp, vertical = 14.dp)
                                    .padding(bottom = 120.dp)
                            ) {
                                Text(
                                    text = "${comic.title} - Chương $chapterNumber",
                                    color = Color(0xFFF5C518),
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    text = textContent,
                                    color = Color.White.copy(alpha = 0.94f),
                                    fontSize = 17.sp,
                                    lineHeight = 28.sp
                                )
                            }
                        } else {
                            Message(
                                text = "Chương này chưa có ảnh",
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                    }

                    PagesState.Error -> Message(
                        text = "Không tải được chương. Bấm để thử lại",
                        modifier = Modifier
                            .align(Alignment.Center)
                            .clickable { reloadKey++ }
                    )

                    is PagesState.Success -> {
                        // Mỗi chương một trạng thái cuộn riêng (đổi chương thì về đầu)
                        val listState = remember(comic.folder, chapterNumber) { LazyListState() }
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 17.dp),
                            // đáy chừa chỗ cho thanh điều khiển nổi
                            contentPadding = PaddingValues(bottom = 110.dp)
                        ) {
                            items(s.urls, key = { it }) { url ->
                                PageImage(url)
                            }
                        }
                    }
                }
            }
        }

        // Thanh điều khiển phía dưới: tim, bình luận, chương trước / sau
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 8.dp)
                .padding(bottom = 4.dp)
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Navy),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(modifier = Modifier.width(14.dp))

            RemoteIcon(
                url = if (liked) ICON_HEART_RED else ICON_HEART_OUTLINE,
                size = 24.dp,
                modifier = Modifier.clickable {
                    if (onToggleLike != null) onToggleLike() else localLiked = !localLiked
                },
                contentDescription = "Thích"
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = likeCountText,
                color = if (liked) HeartRed else Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.width(14.dp))

            // Bình luận: bấm vào icon hoặc số để mở màn bình luận
            Row(
                modifier = Modifier.clickable(onClick = onCommentClick),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RemoteIcon(url = ICON_COMMENT, size = 24.dp, contentDescription = "Bình luận")
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = commentCountText,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            if (onListenClick != null) {
                Spacer(modifier = Modifier.width(14.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isAudioPlaying) Color(0xFFF5C518) else Color.White.copy(alpha = 0.14f))
                        .clickable(onClick = onListenClick)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Headphones,
                        contentDescription = "Nghe truyện",
                        tint = if (isAudioPlaying) Navy else Color(0xFFF5C518),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Nghe",
                        color = if (isAudioPlaying) Navy else Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Chương trước
            RemoteIcon(
                url = ICON_TRIANGLE_LEFT,
                size = 28.dp,
                modifier = Modifier
                    .alpha(if (hasPrev) 1f else 0.3f)
                    .clickable(enabled = hasPrev, onClick = onPrevClick),
                contentDescription = "Chương trước"
            )

            Spacer(modifier = Modifier.width(20.dp))

            // Chương sau (dùng lại icon xoay 180°)
            RemoteIcon(
                url = ICON_TRIANGLE_LEFT,
                size = 28.dp,
                modifier = Modifier
                    .rotate(180f)
                    .alpha(if (hasNext) 1f else 0.3f)
                    .clickable(enabled = hasNext, onClick = onNextClick),
                contentDescription = "Chương sau"
            )

            Spacer(modifier = Modifier.width(16.dp))
        }
    }
}

/** Một trang truyện: rộng bằng khung, cao theo tỉ lệ ảnh. Lúc đang tải giữ chiều cao tạm. */
@Composable
private fun PageImage(url: String) {
    SubcomposeAsyncImage(
        model = url,
        contentDescription = null,
        modifier = Modifier.fillMaxWidth(),
        contentScale = ContentScale.FillWidth,
        loading = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp)
                    .background(Color.White.copy(alpha = 0.06f)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(28.dp))
            }
        },
        error = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .background(Color.White.copy(alpha = 0.06f)),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "Không tải được ảnh", color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp)
            }
        }
    )
}

@Composable
private fun Message(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = Color.White,
        fontSize = 15.sp,
        modifier = modifier.padding(24.dp)
    )
}