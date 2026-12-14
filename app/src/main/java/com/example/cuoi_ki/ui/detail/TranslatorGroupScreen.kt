package com.example.cuoi_ki.ui.detail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.example.cuoi_ki.ui.components.AssetLinks
import com.example.cuoi_ki.ui.components.RemoteIcon
import com.example.cuoi_ki.ui.home.Comic
import com.example.cuoi_ki.ui.home.sampleComics

// ---------------- Dữ liệu mẫu (sau này thay bằng dữ liệu từ Supabase) ----------------
// Danh sách truyện của nhóm dùng lại `sampleComics` (ảnh bìa + tên + lượt thích lấy từ link Supabase).

private const val SAMPLE_GROUP_NAME = "JJay Team"
private const val SAMPLE_SPECIALTY = "Chuyên dịch manhwa"
private const val SAMPLE_GROUP_DESCRIPTION =
    "Fanpage: https://www.facebook.com/profile.php?id=100069582116680\n" +
            "Nếu yêu thích truyện team mình dịch thì mời mình ly cf nhé :3"
private const val SAMPLE_COMIC_COUNT = 24
private const val SAMPLE_FOLLOWERS = 425
private const val SAMPLE_LIKES = 1500

/**
 * Định dạng số lượng ngắn gọn: 425 -> "425", 1500 -> "1.5k", 12000 -> "12k".
 * Backend trả về số nguyên thì gọi hàm này là hiển thị đúng như thiết kế.
 */
fun formatCount(value: Int): String {
    if (value < 1000) return value.toString()
    val tenths = value / 100
    return if (tenths % 10 == 0) "${tenths / 10}k" else "${tenths / 10}.${tenths % 10}k"
}

// ---------------- Link icon (tên tạm, bạn upload lên bucket icon rồi đổi sau) ----------------
// Icon mũi tên quay lại và trái tim trắng dùng lại AssetLinks.BACK / AssetLinks.HEART

private val ICON_HEART_RED = AssetLinks.asset("ic_heart_red.png")

// ---------------- Màu / kích thước ----------------

private val ScreenDark = Color(0xFF111827)
private val ScreenBlue = Color(0xFF3D578D)
private val HeartRed = Color(0xFFFF3B30)
private val FollowPurple = Color(0xFF4F3FC8)      // nút "Theo dõi"
private val FollowingFill = Color(0xFF3A3F50)     // nút khi đã theo dõi (giống nút "Đọc tiếp" ở Thư viện)
private val FollowingStroke = Color(0xFF828282)

// Khung mờ phủ lên ảnh nền (giống màn chi tiết truyện)
private val OverlayStart = 71.dp
private val OverlayTop = Color(0x0D000000)
private val OverlayBottom = Color(0xB3121212)

private val HeroBgHeight = 350.dp
private val SidePadding = 32.dp
private val AvatarSize = 60.dp

// Lưới truyện: 5 hàng, cuộn ngang (cột thứ 2 bị cắt một nửa để gợi ý vuốt)
private const val GridRows = 5
private val GridItemHeight = 64.dp
private val GridItemWidth = 200.dp
private val GridColumnGap = 16.dp
private val GridCoverSize = 54.dp

private val NavSpace = 96.dp                      // chừa chỗ cho thanh điều hướng dưới

private val BackgroundBrush = Brush.verticalGradient(
    0f to ScreenDark,
    0.34f to ScreenDark,
    1f to ScreenBlue
)

// ---------------- Bản bọc tạm: giữ trạng thái + dữ liệu mẫu trong bộ nhớ ----------------
// Khi làm backend: lấy thông tin nhóm dịch + danh sách truyện từ ViewModel / Supabase rồi gọi
// TranslatorGroupScreenContent bên dưới, phần giao diện giữ nguyên.

@Composable
fun TranslatorGroupScreen(
    modifier: Modifier = Modifier,
    onBackClick: () -> Unit = {},
    onComicClick: (Comic) -> Unit = {}
) {
    var isFollowing by rememberSaveable { mutableStateOf(false) }
    var isLiked by rememberSaveable { mutableStateOf(false) }

    TranslatorGroupScreenContent(
        name = SAMPLE_GROUP_NAME,
        specialty = SAMPLE_SPECIALTY,
        description = SAMPLE_GROUP_DESCRIPTION,
        avatarUrl = sampleComics.getOrNull(1)?.coverUrl.orEmpty(),    // TODO: ảnh đại diện nhóm
        bannerUrl = sampleComics.firstOrNull()?.bannerUrl.orEmpty(),  // TODO: ảnh nền của nhóm
        comicCount = SAMPLE_COMIC_COUNT,
        followerCount = SAMPLE_FOLLOWERS + if (isFollowing) 1 else 0,
        likeCount = SAMPLE_LIKES + if (isLiked) 1 else 0,
        comics = sampleComics,
        isFollowing = isFollowing,
        isLiked = isLiked,
        onBackClick = onBackClick,
        onFollowClick = { isFollowing = !isFollowing },   // TODO: gọi API theo dõi / bỏ theo dõi
        onLikeClick = { isLiked = !isLiked },             // TODO: gọi API thích nhóm
        onComicClick = onComicClick,
        modifier = modifier
    )
}

// ---------------- Giao diện thuần (không giữ dữ liệu, backend dùng lại nguyên) ----------------

@Composable
fun TranslatorGroupScreenContent(
    name: String,
    specialty: String,
    description: String,
    avatarUrl: String,
    bannerUrl: String,
    comicCount: Int,
    followerCount: Int,
    likeCount: Int,
    comics: List<Comic>,
    isFollowing: Boolean,
    isLiked: Boolean,
    onBackClick: () -> Unit,
    onFollowClick: () -> Unit,
    onLikeClick: () -> Unit,
    onComicClick: (Comic) -> Unit,
    modifier: Modifier = Modifier
) {
    val gridState = rememberLazyGridState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundBrush)
    ) {
        // Ảnh nền phía trên: làm mờ nhẹ + khung mờ phủ lên (giống màn chi tiết truyện)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(HeroBgHeight)
                .clipToBounds()
        ) {
            AsyncImage(
                model = bannerUrl,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(10.dp, BlurredEdgeTreatment.Unbounded),
                contentScale = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(OverlayTop, OverlayBottom),
                                startY = OverlayStart.toPx(),
                                endY = size.height
                            )
                        )
                    }
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(40.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, ScreenDark)))
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Thanh tiêu đề: nút quay lại + chữ "Nhóm dịch" ở giữa (không có nút 3 chấm)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 12.dp)
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onBackClick),
                    contentAlignment = Alignment.Center
                ) {
                    RemoteIcon(url = AssetLinks.BACK, size = 24.dp, contentDescription = "Quay lại")
                }
                Text(
                    text = "Nhóm dịch",
                    color = Color.White,
                    fontSize = 16.sp,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            // Phần còn lại cuộn dọc được (máy màn hình thấp vẫn xem hết)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                // Ảnh đại diện + tên + chuyên môn
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = SidePadding)
                        .padding(top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AsyncImage(
                        model = avatarUrl,
                        contentDescription = name,
                        modifier = Modifier
                            .size(AvatarSize)
                            .clip(CircleShape)
                            .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                            .background(Color.White.copy(alpha = 0.12f)),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = name,
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = specialty,
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Giới thiệu nhóm
                Text(
                    text = description,
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = SidePadding)
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Đường kẻ ngang
                Box(
                    modifier = Modifier
                        .padding(horizontal = SidePadding)
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color.White.copy(alpha = 0.8f))
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Thống kê: Truyện / Người theo dõi / Thích
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = SidePadding)
                ) {
                    listOf(
                        formatCount(comicCount) to "Truyện",
                        formatCount(followerCount) to "Người theo dõi",
                        formatCount(likeCount) to "Thích"
                    ).forEach { (value, label) ->
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = value,
                                color = Color.White,
                                fontSize = 24.sp,
                                maxLines = 1
                            )
                            Text(
                                text = label,
                                color = Color.White.copy(alpha = 0.7f),
                                fontSize = 12.sp,
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Nút Theo dõi + nút thích (trái tim)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = SidePadding),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onFollowClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isFollowing) FollowingFill else FollowPurple,
                            contentColor = Color.White
                        ),
                        border = if (isFollowing) BorderStroke(1.dp, FollowingStroke) else null,
                        elevation = ButtonDefaults.buttonElevation(0.dp)
                    ) {
                        Text(
                            text = if (isFollowing) "Đang theo dõi" else "Theo dõi",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .border(1.dp, Color.White.copy(alpha = 0.8f), CircleShape)
                            .clickable(onClick = onLikeClick),
                        contentAlignment = Alignment.Center
                    ) {
                        RemoteIcon(
                            url = if (isLiked) ICON_HEART_RED else AssetLinks.HEART,
                            size = 24.dp,
                            contentDescription = if (isLiked) "Bỏ thích" else "Thích"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Danh sách truyện của nhóm: lưới 5 hàng, cuộn ngang
                LazyHorizontalGrid(
                    state = gridState,
                    rows = GridCells.Fixed(GridRows),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(GridItemHeight * GridRows),
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(GridColumnGap)
                ) {
                    items(comics, key = { it.id }) { comic ->
                        Row(
                            modifier = Modifier
                                .width(GridItemWidth)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onComicClick(comic) },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = comic.coverUrl,
                                contentDescription = comic.title,
                                modifier = Modifier
                                    .size(GridCoverSize)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.White.copy(alpha = 0.12f)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = comic.title,
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    RemoteIcon(url = ICON_HEART_RED, size = 14.dp)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = comic.likes,
                                        color = HeartRed,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Thanh trượt cho biết đang xem tới đâu của danh sách
                GridScrollBar(
                    state = gridState,
                    rows = GridRows,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )

                // Đáy chừa chỗ cho thanh điều hướng
                Spacer(
                    modifier = Modifier
                        .navigationBarsPadding()
                        .height(NavSpace)
                )
            }
        }
    }
}

/** Thanh trượt ngang: đoạn trắng dài/ngắn và vị trí theo mức cuộn của lưới truyện. */
@Composable
private fun GridScrollBar(
    state: LazyGridState,
    rows: Int,
    modifier: Modifier = Modifier
) {
    val cellPx = with(LocalDensity.current) { (GridItemWidth + GridColumnGap).toPx() }

    // first = độ dài đoạn trắng (0..1), second = vị trí bắt đầu (0..1) so với cả thanh
    val thumb by remember(state, cellPx) {
        derivedStateOf {
            val info = state.layoutInfo
            val totalCols = (info.totalItemsCount + rows - 1) / rows
            val viewCols = info.viewportSize.width / cellPx
            if (totalCols <= 0 || viewCols >= totalCols) {
                1f to 0f
            } else {
                val scrolled = (state.firstVisibleItemIndex / rows) +
                        state.firstVisibleItemScrollOffset / cellPx
                val length = viewCols / totalCols
                val progress = (scrolled / (totalCols - viewCols)).coerceIn(0f, 1f)
                length to progress * (1f - length)
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(3.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(Color.White.copy(alpha = 0.2f))
    ) {
        Box(
            modifier = Modifier
                .offset(x = maxWidth * thumb.second)
                .width(maxWidth * thumb.first)
                .fillMaxHeight()
                .clip(RoundedCornerShape(2.dp))
                .background(Color.White)
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0A112C, widthDp = 375, heightDp = 800)
@Composable
private fun TranslatorGroupScreenPreview() {
    TranslatorGroupScreen()
}