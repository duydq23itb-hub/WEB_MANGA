package com.example.cuoi_ki.ui.home

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.example.cuoi_ki.ui.components.AssetLinks
import com.example.cuoi_ki.ui.components.RemoteIcon
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// ---------------- Dữ liệu mẫu (sau này thay bằng dữ liệu từ Supabase) ----------------

data class Comic(
    val id: Int,
    val title: String,
    val likes: String,
    val coverUrl: String,    // ảnh bìa dọc, dùng trong danh sách
    val bannerUrl: String,   // ảnh ngang lớn, dùng ở thanh trượt phía trên
    val folder: String       // tên thư mục truyện trong bucket "truyen" (dùng để lấy ảnh các chương)
)

// folder = tên thư mục trong bucket "truyen" (đúng từng chữ, kể cả hoa/thường)
private fun comicOf(id: Int, title: String, likes: String, folder: String): Comic {
    val image = AssetLinks.comic("$folder/$folder.png")
    val image2 = AssetLinks.comic("$folder/bia.png")
    return Comic(id, title, likes, coverUrl = image, bannerUrl = image2, folder = folder)
}

val sampleComics = listOf(
    comicOf(1, "Howl's Moving Castle", "+27k", "howls moving castle"),
    comicOf(2, "The promised Neverland", "+21k", "The promised Neverland"),
    comicOf(3, "Blood on the tracks", "+18k", "Blood on the tracks"),
    comicOf(4, "The lost time August", "+15k", "The lost time August"),
    comicOf(5, "Forget me not", "+12k", "Forget me not"),   // chưa có thư mục -> hiện ô xám
    comicOf(6, "Chainsaw Man", "+10k", "Chainsaw Man"),      //
    comicOf(7, "Đại tượng vô hình", "+10k", "Dai tuong vo hinh"),
    comicOf(8, "Hiệp Sĩ Sống Vì Ngày Hôm Nay", "+10k", "Hiep si song vi ngay hom nay"),
    comicOf(9, "Máu lạnh", "+9k", "Mau lanh")
)

// ---------------- Kích thước / màu theo Figma ----------------

private val HeroHeight = 331.dp
private val CardWidth = 118.dp
private val CardHeight = 171.dp
private val CardGap = 17.dp
private val DotShort = 13.dp
private val DotLong = 50.dp
private const val AutoScrollDelayMs = 3500L

private val ScreenDark = Color(0xFF111827)
private val ScreenBlue = Color(0xFF3D578D)
private val SearchCircle = Color(0xFF0A112C)

// Gradient nền "Backgroundn": 111827 (đến 34%) -> 3D578D (100%)
private val BackgroundBrush = Brush.verticalGradient(
    0f to ScreenDark,
    0.34f to ScreenDark,
    1f to ScreenBlue
)

// ---------------- Màn hình ----------------

@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    heroComics: List<Comic> = sampleComics.take(5),
    trendingComics: List<Comic> = sampleComics,
    favoriteComics: List<Comic> = sampleComics.drop(1) + sampleComics.take(1),
    onComicClick: (Comic) -> Unit = {},
    onSearchClick: () -> Unit = {}
) {
    val safeHero = if (heroComics.isNotEmpty()) heroComics else sampleComics.take(5)
    val safeTrending = if (trendingComics.isNotEmpty()) trendingComics else sampleComics
    val safeFavorites = if (favoriteComics.isNotEmpty()) favoriteComics else sampleComics

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundBrush)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            // chừa chỗ cho thanh điều hướng phía dưới
            contentPadding = PaddingValues(bottom = 140.dp)
        ) {
            item {
                HeroCarousel(
                    comics = safeHero,
                    onComicClick = onComicClick,
                    onSearchClick = onSearchClick
                )
            }
            item { Spacer(modifier = Modifier.height(16.dp)) }
            item { ComicSection(title = "Thịnh hành", comics = safeTrending, onComicClick = onComicClick) }
            item { Spacer(modifier = Modifier.height(18.dp)) }
            item { ComicSection(title = "Được yêu thích", comics = safeFavorites, onComicClick = onComicClick) }
        }
    }
}

// ---------------- Thanh trượt truyện nổi bật ----------------

@Composable
private fun HeroCarousel(
    comics: List<Comic>,
    onComicClick: (Comic) -> Unit,
    onSearchClick: () -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { comics.size })
    val isDragged by pagerState.interactionSource.collectIsDraggedAsState()

    // Tự động trượt: mỗi lần đổi trang hoặc người dùng vừa thả tay thì đếm lại từ đầu.
    // Đang chạm / kéo thì không tự trượt.
    LaunchedEffect(pagerState.settledPage, isDragged) {
        if (!isDragged) {
            delay(AutoScrollDelayMs)
            pagerState.animateScrollToPage((pagerState.currentPage + 1) % comics.size)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(HeroHeight)
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            HeroPage(comic = comics[page], onClick = { onComicClick(comics[page]) })
        }

        // Nút tìm kiếm
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 24.dp, end = 16.dp)
                .size(40.dp)
                .clip(CircleShape)
                .background(SearchCircle.copy(alpha = 0.7f))
                .clickable(onClick = onSearchClick),
            contentAlignment = Alignment.Center
        ) {
            RemoteIcon(url = AssetLinks.SEARCH, size = 20.dp, contentDescription = "Tìm kiếm")
        }

        // Các thanh trắng nhỏ: thanh của truyện đang xem sẽ dài hơn
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 22.dp, bottom = 23.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(comics.size) { index ->
                val selected = pagerState.currentPage == index
                val dotWidth by animateDpAsState(
                    targetValue = if (selected) DotLong else DotShort,
                    label = "dotWidth"
                )
                Box(
                    modifier = Modifier
                        .width(dotWidth)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(if (selected) Color.White else Color.White.copy(alpha = 0.6f))
                )
            }
        }
    }
}

@Composable
private fun HeroPage(comic: Comic, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onClick)
    ) {
        AsyncImage(
            model = comic.bannerUrl,
            contentDescription = comic.title,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            placeholder = ColorPainter(Color(0xFF1E2A44)),
            error = ColorPainter(Color(0xFF1E2A44))
        )

        // Lớp phủ: tối nhẹ phía trên, tối dần phía dưới để hòa vào nền
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color(0x66111827),
                        0.35f to Color.Transparent,
                        0.65f to Color(0x33111827),
                        1f to ScreenDark
                    )
                )
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 22.dp, bottom = 43.dp)
        ) {
            Text(
                text = "Chapter mới",
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 13.sp
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = comic.title.uppercase(),
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                RemoteIcon(url = AssetLinks.HEART, size = 20.dp)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = comic.likes,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

// ---------------- Danh sách truyện (Thịnh hành / Được yêu thích) ----------------

@Composable
fun ComicSection(
    title: String,
    comics: List<Comic>,
    onComicClick: (Comic) -> Unit,
    subtitle: (Comic) -> String? = { null }
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )

            // Mũi tên: dùng lại ic_back xoay 180°. Bấm vào thì danh sách trượt sang phải ~2 truyện,
            // hết danh sách thì quay lại đầu.
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable {
                        scope.launch {
                            if (listState.canScrollForward) {
                                val step = with(density) { (CardWidth + CardGap).toPx() * 2 }
                                listState.animateScrollBy(step)
                            } else {
                                listState.animateScrollToItem(0)
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                RemoteIcon(
                    url = AssetLinks.BACK,
                    size = 24.dp,
                    modifier = Modifier.rotate(180f),
                    contentDescription = "Xem thêm"
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(CardGap)
        ) {
            items(comics, key = { it.id }) { comic ->
                ComicCard(comic = comic, subtitle = subtitle(comic), onClick = { onComicClick(comic) })
            }
        }
    }
}

@Composable
private fun ComicCard(comic: Comic, subtitle: String?, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(CardWidth)
            .clickable(onClick = onClick)
    ) {
        AsyncImage(
            model = comic.coverUrl,
            contentDescription = comic.title,
            modifier = Modifier
                .size(CardWidth, CardHeight)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(alpha = 0.12f)),
            contentScale = ContentScale.Crop
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = comic.title,
            color = Color.White,
            fontSize = 13.sp,
            maxLines = if (subtitle != null) 1 else 2,
            overflow = TextOverflow.Ellipsis
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 11.sp,
                maxLines = 1
            )
        }
    }
}