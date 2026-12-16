package com.example.cuoi_ki.ui.detail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.example.cuoi_ki.ui.components.AssetLinks
import com.example.cuoi_ki.ui.components.RemoteIcon
import com.example.cuoi_ki.ui.home.Comic
import com.example.cuoi_ki.ui.home.ComicSection
import com.example.cuoi_ki.ui.home.sampleComics

// ---------------- Dữ liệu mẫu (sau này thay bằng dữ liệu từ Supabase) ----------------

data class Chapter(
    val number: Int,
    val date: String,
    val thumbUrl: String,
    val isRead: Boolean,        // đã đọc -> hiện mờ
    val isBookmarked: Boolean,  // đã đánh dấu -> bookmark màu vàng
    val isNew: Boolean          // chương mới nhất -> chữ nghiêng
)

private const val SAMPLE_AUTHOR = "Lee Hyeon Min"   // TODO: lấy từ dữ liệu truyện
private const val SAMPLE_GROUP = "Mirori Team"      // TODO: nhóm dịch
private const val SAMPLE_RATING = "4.4"             // TODO: lấy từ dữ liệu truyện

// TODO: lấy nội dung từ dữ liệu truyện
private const val SAMPLE_DESCRIPTION =
    "“Cậu là một thiên tài.” Những lời tôi nghe khi còn nhỏ thật độc hại. " +
            "Ankrid mơ ước trở thành hiệp sĩ nhưng nhanh chóng nhận ra rằng đó là một giấc mơ viển vông. " +
            "“Cậu định ăn một con dao với kỹ năng đó à?” Một số người cười. “Dừng lại đi.” " +
            "Có người khuyên: Tuy nhiên, giấc mơ đã phai nhạt vẫn còn đó. " +
            "Anh ta ngủ ít hơn, chạy nhiều hơn và đu dây nhiều hơn. Có một ngày anh ta đã sống như vậy. " +
            "Anh ta chết sau khi bị đâm vào cổ trên chiến trường. " +
            "Ankrid mở mắt ra lần nữa và thấy mình đã trở lại 'sáng nay' lúc trước khi chết."

// TODO: thể loại thật của từng truyện (tên + màu nền, nền được phủ 30% độ mờ như Figma)
private val sampleGenres = listOf(
    "Phiêu lưu" to Color(0xFF26CA41),
    "Hành động" to Color(0xFFFF3B30),
    "Manhwa" to Color(0xFFE0DC2C),
    "Fantasy" to Color(0xFF9B4DFF),
    "Siêu nhiên" to Color(0xFF2D9CFF),
    "Webtoon" to Color(0xFFD946EF),
    "Shounen" to Color(0xFFB0B0C0)
)

private val sampleDates = listOf(
    "05-05-2025", "28-04-2025", "21-04-2025", "13-04-2025", "07-04-2025", "03-04-2025"
)

private fun sampleChapters(thumbUrl: String): List<Chapter> =
    (43 downTo 1).mapIndexed { index, number ->
        Chapter(
            number = number,
            date = sampleDates.getOrElse(index) { "01-04-2025" },
            thumbUrl = thumbUrl,            // TODO: mỗi chương một ảnh riêng
            isRead = number <= 40,
            isBookmarked = number == 40,
            isNew = number == 43
        )
    }

// TODO: chương mới nhất thật của từng truyện (đang là số giả)
private fun latestChapterText(comic: Comic): String = "Chương ${(comic.id * 37) % 500 + 1}"

// ---------------- Link icon (tên tạm, bạn upload lên bucket icon rồi đổi sau) ----------------

private val ICON_HEART_RED = AssetLinks.asset("ic_heart_red.png")
private val ICON_STAR = AssetLinks.asset("ic_star.png")
private val ICON_BOOKMARK = AssetLinks.asset("ic_bookmark.png")
private val ICON_BOOKMARK_YELLOW = AssetLinks.asset("ic_bookmark_yellow.png")

// ---------------- Màu / kích thước ----------------

private val ScreenDark = Color(0xFF111827)
private val ScreenBlue = Color(0xFF3D578D)
private val Navy = Color(0xFF0A112C)
private val HeartRed = Color(0xFFFF3B30)
private val RatingYellow = Color(0xFFF5C518)
private val CoverStroke = Color(0xFFA68A8A)

private val UnreadFill = Color(0xFF31636C)                     // chương chưa đọc
private val ReadFill = Color(0xFF143948).copy(alpha = 0.69f)   // chương đã đọc
private val ItemStroke = Color(0xFF231F20)

// Khung chứa danh sách chương: nhạt hơn thanh điều hướng (0A112C) một chút
private val PanelFill = Color(0xFF121E44)

// Khung mờ phủ lên ảnh truyện (theo Figma): từ 71dp trở xuống, 000000 5% -> 121212 70%
private val OverlayStart = 71.dp
private val OverlayTop = Color(0x0D000000)
private val OverlayBottom = Color(0xB3121212)

private val HeroBgHeight = 350.dp          // ảnh truyện phía sau (cao hơn để ló ra dưới ảnh bìa)
private val CoverWidth = 145.dp
private val CoverHeight = 207.dp
private val ChapterItemHeight = 72.dp      // chiều cao mỗi khung chương
private val ChapterItemGap = 8.dp          // khoảng cách giữa các khung chương

// Khung chương kết thúc ở khoảng giữa thanh điều hướng:
// thanh cách đáy 4dp + nửa chiều cao thanh (31dp) = 35dp (chưa tính thanh điều hướng hệ thống)
private val PanelBottomGap = 35.dp

private val BackgroundBrush = Brush.verticalGradient(
    0f to ScreenDark,
    0.34f to ScreenDark,
    1f to ScreenBlue
)

private val tabTitles = listOf("SỐ CHƯƠNG", "GIỚI THIỆU", "TƯƠNG TỰ")

// ---------------- Màn hình ----------------

@Composable
fun ComicDetailScreen(
    comic: Comic,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    author: String = SAMPLE_AUTHOR,
    groupName: String = SAMPLE_GROUP,
    rating: String = SAMPLE_RATING,
    description: String = SAMPLE_DESCRIPTION,
    genres: List<Pair<String, Color>> = sampleGenres,
    externalChapters: List<Chapter>? = null,
    isFavoriteExternal: Boolean? = null,
    similarSections: List<Pair<String, List<Comic>>>? = null,
    latestChapterOf: (Comic) -> String = ::latestChapterText,
    onReadClick: () -> Unit = {},
    onListenClick: (() -> Unit)? = null,
    onToggleFavorite: (() -> Unit)? = null,
    onToggleChapterBookmark: ((Chapter) -> Unit)? = null,
    downloadedChapters: Set<Int> = emptySet(),
    downloadingChapters: Set<Int> = emptySet(),
    onDownloadChapterClick: ((Chapter) -> Unit)? = null,
    userRating: Int = 0,
    onRateComic: ((Int) -> Unit)? = null,
    isComicLiked: Boolean = false,
    onToggleComicLike: (() -> Unit)? = null,
    isCheckingChapters: Boolean = false,
    onChapterClick: (Chapter) -> Unit = {},
    onComicClick: (Comic) -> Unit = {},    // bấm vào truyện ở tab "Tương tự"
    onGroupClick: () -> Unit = {}          // bấm vào tên nhóm dịch -> mở màn Nhóm dịch
) {
    var selectedTab by rememberSaveable(comic.id) { mutableIntStateOf(0) }
    var localBookmarked by rememberSaveable(comic.id) { mutableStateOf(false) }
    var showRatingDialog by rememberSaveable(comic.id) { mutableStateOf(false) }
    var draftStars by rememberSaveable(comic.id, userRating) {
        mutableIntStateOf(if (userRating in 1..5) userRating else 5)
    }
    val comicBookmarked = isFavoriteExternal ?: localBookmarked
    val localChapters = remember(comic.id) {
        mutableStateListOf<Chapter>().apply { addAll(sampleChapters(comic.coverUrl)) }
    }
    val chapters: List<Chapter> = externalChapters ?: localChapters

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundBrush)
    ) {
        // Ảnh truyện phía sau: làm mờ nhẹ + khung mờ phủ lên
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(HeroBgHeight)
                .clipToBounds()
        ) {
            AsyncImage(
                model = comic.bannerUrl,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(10.dp, BlurredEdgeTreatment.Unbounded),
                contentScale = ContentScale.Crop
            )
            // Khung mờ theo Figma: bắt đầu từ y = 71dp, chuyển dần từ 000000 (5%) xuống 121212 (70%)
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
            // Phủ thêm một đoạn ngắn ở đáy để ảnh hòa vào nền, không bị lộ mép
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(40.dp)
                    .background(
                        Brush.verticalGradient(listOf(Color.Transparent, ScreenDark))
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Nút quay lại
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
            ) {
                Box(
                    modifier = Modifier
                        .padding(start = 16.dp, top = 4.dp)
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Navy.copy(alpha = 0.6f))
                        .clickable(onClick = onBackClick),
                    contentAlignment = Alignment.Center
                ) {
                    RemoteIcon(url = AssetLinks.BACK, size = 20.dp, contentDescription = "Quay lại")
                }
            }

            // Ảnh bìa + thông tin truyện
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AsyncImage(
                    model = comic.coverUrl,
                    contentDescription = comic.title,
                    modifier = Modifier
                        .size(CoverWidth, CoverHeight)
                        .clip(RoundedCornerShape(19.dp))
                        .border(2.dp, CoverStroke, RoundedCornerShape(19.dp))
                        .background(Color.White.copy(alpha = 0.12f)),
                    contentScale = ContentScale.Crop,
                    placeholder = ColorPainter(Color.White.copy(alpha = 0.12f))
                )

                Spacer(modifier = Modifier.width(15.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = comic.title,
                        color = Color.White,
                        fontSize = 21.sp,
                        lineHeight = 25.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = author,
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 16.sp
                    )
                    Text(
                        text = "Nhóm dịch: $groupName",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 14.sp,
                        fontStyle = FontStyle.Italic,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable(onClick = onGroupClick)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Lượt thích (check từ CSDL & bấm thả tim trực tiếp) + điểm đánh giá (1-5 sao)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = onToggleComicLike != null) {
                                    onToggleComicLike?.invoke()
                                }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RemoteIcon(
                                url = if (isComicLiked || onToggleComicLike == null) ICON_HEART_RED else AssetLinks.HEART,
                                size = 20.dp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = comic.likes,
                                color = if (isComicLiked || onToggleComicLike == null) HeartRed else Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = onRateComic != null) {
                                    draftStars = if (userRating in 1..5) userRating else 5
                                    showRatingDialog = true
                                }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RemoteIcon(url = ICON_STAR, size = 20.dp)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (userRating > 0) "$rating ($userRating★)" else rating,
                                color = RatingYellow,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Nút Đọc tiếp + Nghe truyện + Bookmark
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            onClick = onReadClick,
                            modifier = Modifier.size(if (onListenClick != null) 100.dp else 130.dp, 44.dp),
                            shape = RoundedCornerShape(22.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Navy.copy(alpha = 0.85f),
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(0.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.15f)),
                            elevation = ButtonDefaults.buttonElevation(0.dp)
                        ) {
                            Text(
                                text = "Đọc tiếp",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        if (onListenClick != null) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Button(
                                onClick = onListenClick,
                                modifier = Modifier.size(66.dp, 44.dp),
                                shape = RoundedCornerShape(22.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = RatingYellow,
                                    contentColor = Navy
                                ),
                                contentPadding = PaddingValues(0.dp),
                                elevation = ButtonDefaults.buttonElevation(0.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Headphones,
                                    contentDescription = "Nghe truyện",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        RemoteIcon(
                            url = if (comicBookmarked) ICON_BOOKMARK_YELLOW else ICON_BOOKMARK,
                            size = 30.dp,
                            modifier = Modifier.clickable {
                                if (onToggleFavorite != null) onToggleFavorite()
                                else localBookmarked = !localBookmarked
                            },
                            contentDescription = "Lưu truyện"
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Tab: SỐ CHƯƠNG / GIỚI THIỆU / TƯƠNG TỰ
            DetailTabs(
                selected = selectedTab,
                onSelect = { selectedTab = it }
            )

            Spacer(modifier = Modifier.height(4.dp))

            when (selectedTab) {
                0 -> {
                    // Khung chứa các chương: chỉ có ở tab SỐ CHƯƠNG, kết thúc ở khoảng giữa thanh điều hướng
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp)
                            .navigationBarsPadding()
                            .padding(bottom = PanelBottomGap)
                            .clip(RoundedCornerShape(16.dp))
                            .background(PanelFill)
                    ) {
                        if (isCheckingChapters && chapters.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = RatingYellow, modifier = Modifier.size(28.dp))
                            }
                        } else if (chapters.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Chưa có thư mục chap nào trong kho truyện trên Supabase",
                                    color = Color.White.copy(alpha = 0.75f),
                                    fontSize = 14.sp
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                // đáy chừa chỗ cho phần khung bị thanh điều hướng che
                                contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 10.dp, bottom = 48.dp),
                                verticalArrangement = Arrangement.spacedBy(ChapterItemGap)
                            ) {
                                itemsIndexed(chapters, key = { _, chapter -> chapter.number }) { index, chapter ->
                                    ChapterItem(
                                        chapter = chapter,
                                        isDownloaded = chapter.number in downloadedChapters,
                                        isDownloading = chapter.number in downloadingChapters,
                                        onClick = { onChapterClick(chapter) },
                                        onDownloadClick = onDownloadChapterClick?.let { cb ->
                                            { cb(chapter) }
                                        },
                                        onBookmarkClick = {
                                            if (onToggleChapterBookmark != null) {
                                                onToggleChapterBookmark(chapter)
                                            } else {
                                                localChapters[index] = chapter.copy(isBookmarked = !chapter.isBookmarked)
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                1 -> IntroTab(
                    genres = genres,
                    description = description,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )

                else -> SimilarTab(
                    comic = comic,
                    sections = similarSections,
                    latestChapterOf = latestChapterOf,
                    onComicClick = onComicClick,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
            }
        }

        if (showRatingDialog && onRateComic != null) {
            AlertDialog(
                onDismissRequest = { showRatingDialog = false },
                containerColor = PanelFill,
                titleContentColor = Color.White,
                textContentColor = Color.White,
                title = {
                    Text(
                        text = "Đánh giá truyện",
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp
                    )
                },
                text = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = comic.title,
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 14.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            (1..5).forEach { star ->
                                IconButton(onClick = { draftStars = star }) {
                                    Icon(
                                        imageVector = if (star <= draftStars) Icons.Default.Star else Icons.Default.StarBorder,
                                        contentDescription = "$star sao",
                                        tint = RatingYellow,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = "Bạn chọn: $draftStars / 5 sao",
                            color = RatingYellow,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onRateComic(draftStars)
                            showRatingDialog = false
                        }
                    ) {
                        Text("Gửi đánh giá", color = RatingYellow, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showRatingDialog = false }) {
                        Text("Hủy", color = Color.White.copy(alpha = 0.75f))
                    }
                }
            )
        }
    }
}

// ---------------- Tab GIỚI THIỆU ----------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IntroTab(
    genres: List<Pair<String, Color>>,
    description: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(top = 14.dp, bottom = 140.dp)   // đáy chừa chỗ cho thanh điều hướng
    ) {
        Text(
            text = "Thể loại:",
            color = Color.White,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 23.dp)
        )

        Spacer(modifier = Modifier.height(8.dp))

        FlowRow(
            modifier = Modifier.padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            genres.forEach { (name, color) ->
                GenreChip(name = name, color = color)
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        Text(
            text = "Nội dung:",
            color = Color.White,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 23.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = description,
            color = Color.White.copy(alpha = 0.92f),
            fontSize = 15.sp,
            lineHeight = 24.sp,
            fontStyle = FontStyle.Italic,
            modifier = Modifier.padding(horizontal = 23.dp)
        )
    }
}

/** Nút thể loại: bo góc 15, cao 32dp, nền là màu thể loại phủ 30% độ mờ. */
@Composable
private fun GenreChip(name: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(15.dp))
            .background(color.copy(alpha = 0.3f))
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        Text(
            text = name,
            color = Color.White,
            fontSize = 14.sp,
            maxLines = 1
        )
    }
}

// ---------------- Tab TƯƠNG TỰ ----------------

@Composable
private fun SimilarTab(
    comic: Comic,
    sections: List<Pair<String, List<Comic>>>?,
    latestChapterOf: (Comic) -> String,
    onComicClick: (Comic) -> Unit,
    modifier: Modifier = Modifier
) {
    val resolvedSections = remember(comic.id, sections) {
        if (!sections.isNullOrEmpty()) {
            sections
        } else {
            val others = sampleComics.filter { it.id != comic.id }
            listOf("Siêu nhiên" to others, "Fantasy" to others.reversed())
        }
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(top = 14.dp, bottom = 140.dp)   // đáy chừa chỗ cho thanh điều hướng
    ) {
        resolvedSections.forEachIndexed { idx, (genreTitle, list) ->
            if (idx > 0) Spacer(modifier = Modifier.height(20.dp))
            ComicSection(
                title = genreTitle,
                comics = list,
                onComicClick = onComicClick,
                subtitle = latestChapterOf
            )
        }
    }
}

// ---------------- Thanh tab (dùng chung: chi tiết truyện + thư viện) ----------------

@Composable
fun DetailTabs(
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    titles: List<String> = tabTitles,
    horizontalPadding: Dp = 28.dp
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding)
    ) {
        titles.forEachIndexed { index, label ->
            val isSelected = index == selected
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onSelect(index) }
                    ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = label,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
                // Tab đang chọn: gạch dưới dày; các tab khác: gạch mỏng nối liền nhau
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (isSelected) 2.dp else 1.dp)
                        .background(if (isSelected) Color.White else Color.White.copy(alpha = 0.7f))
                )
            }
        }
    }
}

// ---------------- Một dòng chương ----------------

@Composable
private fun ChapterItem(
    chapter: Chapter,
    onClick: () -> Unit,
    onBookmarkClick: () -> Unit,
    isDownloaded: Boolean = false,
    isDownloading: Boolean = false,
    onDownloadClick: (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(8.dp)
    val textColor = if (chapter.isRead) Color.White.copy(alpha = 0.45f) else Color.White

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(ChapterItemHeight)
            // Đổ bóng (vẽ trước khi cắt/tô nền)
            .shadow(
                elevation = 6.dp,
                shape = shape,
                clip = false,
                ambientColor = Color.Black,
                spotColor = Color.Black
            )
            .clip(shape)
            .background(if (chapter.isRead) ReadFill else UnreadFill)
            .border(1.dp, ItemStroke, shape)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = chapter.thumbUrl,
            contentDescription = null,
            modifier = Modifier
                .size(ChapterItemHeight, ChapterItemHeight)
                .background(Color.White.copy(alpha = 0.1f)),
            contentScale = ContentScale.Crop
        )

        Spacer(modifier = Modifier.width(12.dp))

        Text(
            text = "Chương ${chapter.number}",
            color = textColor,
            fontSize = 16.sp,
            fontStyle = if (chapter.isNew) FontStyle.Italic else FontStyle.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        Text(
            text = chapter.date,
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 13.sp
        )

        if (onDownloadClick != null) {
            Spacer(modifier = Modifier.width(8.dp))
            if (isDownloading) {
                CircularProgressIndicator(
                    color = RatingYellow,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                Icon(
                    imageVector = if (isDownloaded) Icons.Default.DownloadDone else Icons.Default.Download,
                    contentDescription = if (isDownloaded) "Đã tải Offline" else "Tải về đọc Offline",
                    tint = if (isDownloaded) Color(0xFF26CA41) else Color.White.copy(alpha = 0.85f),
                    modifier = Modifier
                        .size(22.dp)
                        .clickable(onClick = onDownloadClick)
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        RemoteIcon(
            url = if (chapter.isBookmarked) ICON_BOOKMARK_YELLOW else ICON_BOOKMARK,
            size = 24.dp,
            modifier = Modifier.clickable(onClick = onBookmarkClick),
            contentDescription = "Đánh dấu chương"
        )

        Spacer(modifier = Modifier.width(10.dp))
    }
}