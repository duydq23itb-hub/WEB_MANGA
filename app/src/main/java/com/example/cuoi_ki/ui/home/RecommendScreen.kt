package com.example.cuoi_ki.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.example.cuoi_ki.ui.components.AssetLinks
import com.example.cuoi_ki.ui.components.RemoteIcon
import kotlinx.coroutines.launch

// ---------------- Model (sau này backend trả về đúng dạng này) ----------------

/** Thông tin hiển thị ở khung bên dưới màn Đề xuất (tên truyện lấy từ Comic). */
data class RecommendInfo(
    val author: String,         // "Yamaguchi Tsubasa"
    val translator: String,     // nhóm dịch: "Mirori Team"
    val description: String     // đoạn giới thiệu ngắn
)

// ---------------- Dữ liệu mẫu (sau này thay bằng dữ liệu từ Supabase) ----------------

private val sampleAuthors = listOf(
    "Yamaguchi Tsubasa", "Lee Hyeon Min", "Kim Dong Hwa", "Tatsuki Fujimoto", "Koyoharu Gotouge"
)

private val sampleTeams = listOf(
    "Mirori Team", "Sky Scan", "Kiwi Comic", "Night Owl Team"
)

/**
 * Hàm lấy thông tin hiển thị cho MỌI truyện (hiện đang là dữ liệu mẫu).
 * Khi làm backend: viết hàm khác cùng kiểu (Comic) -> RecommendInfo rồi truyền vào
 * RecommendScreen(infoOf = ...), phần giao diện giữ nguyên.
 */
fun sampleRecommendInfo(comic: Comic): RecommendInfo = RecommendInfo(
    author = sampleAuthors[comic.id % sampleAuthors.size],
    translator = sampleTeams[comic.id % sampleTeams.size],
    description = "“${comic.title}” kể về một hành trình đầy bất ngờ, nơi nhân vật chính bước ra " +
            "khỏi cuộc sống quen thuộc để khám phá những điều mới mẻ và tìm thấy chính mình " +
            "qua từng trang truyện."
)

// ---------------- Màu / kích thước ----------------

private val RecDark = Color(0xFF111827)
private val RecBlue = Color(0xFF3D578D)
private val RecNavy = Color(0xFF0A112C)

private val PanelShape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
private val PanelBrush = Brush.verticalGradient(
    0f to RecNavy,
    0.45f to RecDark,
    1f to RecBlue
)

// Chừa chỗ cho thanh điều hướng dưới: cao 62 + 22 = 84dp, cách đáy 4dp, thêm 8dp thở
private val NavSpace = 96.dp

// Kích thước chữ CỐ ĐỊNH: đổi truyện thì chữ không to/nhỏ theo
private const val TITLE_LINES = 2
private const val DESC_LINES = 4

/** Cắt phần đệm thừa trên/dưới của font để các dòng chữ khít nhau. */
private val TightLines = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.Both
)

// ---------------- Bản bọc: giữ trạng thái trang đang xem ----------------

@Composable
fun RecommendScreen(
    modifier: Modifier = Modifier,
    comics: List<Comic> = sampleComics,
    infoOf: (Comic) -> RecommendInfo = ::sampleRecommendInfo,
    onReadClick: (Comic) -> Unit = {}
) {
    val pagerState = rememberPagerState(pageCount = { comics.size })

    RecommendScreenContent(
        comics = comics,
        infoOf = infoOf,
        pagerState = pagerState,
        onReadClick = onReadClick,
        modifier = modifier
    )
}

// ---------------- Giao diện thuần (backend dùng lại nguyên) ----------------

@Composable
fun RecommendScreenContent(
    comics: List<Comic>,
    infoOf: (Comic) -> RecommendInfo,
    pagerState: PagerState,
    onReadClick: (Comic) -> Unit,
    modifier: Modifier = Modifier
) {
    if (comics.isEmpty()) {
        Box(modifier = modifier.fillMaxSize().background(RecDark))
        return
    }

    val scope = rememberCoroutineScope()

    // Chuyển truyện: bấm mũi tên (hết danh sách thì quay vòng)
    fun go(delta: Int) {
        scope.launch {
            val n = comics.size
            pagerState.animateScrollToPage((pagerState.currentPage + delta + n) % n)
        }
    }

    val comic = comics[pagerState.currentPage.coerceIn(0, comics.lastIndex)]
    val info = infoOf(comic)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(RecDark)
    ) {
        // Ảnh bìa phủ kín màn hình, vuốt ngang để đổi truyện
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            AsyncImage(
                model = comics[page].coverUrl,
                contentDescription = comics[page].title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                placeholder = ColorPainter(Color(0xFF1E2A44)),
                error = ColorPainter(Color(0xFF1E2A44))
            )
        }

        // Lớp phủ mờ phía trên để thanh trạng thái dễ nhìn
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(120.dp)
                .background(Brush.verticalGradient(listOf(Color(0x99111827), Color.Transparent)))
        )

        // Hai nút mũi tên trái / phải, nằm giữa phần ảnh phía trên khung thông tin
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.6f)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ArrowButton(onClick = { go(-1) }, rotated = false, description = "Truyện trước")
            Spacer(modifier = Modifier.weight(1f))
            ArrowButton(onClick = { go(1) }, rotated = true, description = "Truyện sau")
        }

        // Khung thông tin phía dưới
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .clip(PanelShape)
                .background(PanelBrush)
                .navigationBarsPadding()
                .padding(start = 28.dp, end = 28.dp, top = 26.dp, bottom = NavSpace)
        ) {
            Text(
                text = "Đọc thử ngay",
                color = Color.White.copy(alpha = 0.9f),
                style = TextStyle(
                    fontSize = 14.sp,
                    lineHeight = 18.sp,
                    lineHeightStyle = TightLines
                ),
                modifier = Modifier.padding(start = 8.dp)
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Tên truyện: chữ cố định 34sp, khung cao đúng 2 dòng, dài quá thì cắt bằng "…"
            Box(modifier = Modifier.height(40.dp * TITLE_LINES)) {
                Text(
                    text = comic.title,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = TextStyle(
                        fontSize = 34.sp,
                        lineHeight = 40.sp,
                        lineHeightStyle = TightLines
                    ),
                    maxLines = TITLE_LINES,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Mô tả: luôn chiếm đúng 4 dòng
            Text(
                text = info.description,
                color = Color.White.copy(alpha = 0.95f),
                fontStyle = FontStyle.Italic,
                style = TextStyle(
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    lineHeightStyle = TightLines
                ),
                minLines = DESC_LINES,
                maxLines = DESC_LINES,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Tác giả + nhóm dịch (trái) và nút Đọc thử (phải)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Tác giả: ${info.author}",
                        color = Color.White.copy(alpha = 0.6f),
                        style = TextStyle(
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            lineHeightStyle = TightLines
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Nhóm dịch: ${info.translator}",
                        color = Color.White.copy(alpha = 0.6f),
                        style = TextStyle(
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            lineHeightStyle = TightLines
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                TrialButton(onClick = { onReadClick(comic) })
            }
        }
    }
}

/** Nút tròn mũi tên: dùng lại ic_back, nút "sau" xoay 180°. */
@Composable
private fun ArrowButton(
    onClick: () -> Unit,
    rotated: Boolean,
    description: String
) {
    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .background(RecNavy.copy(alpha = 0.7f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        RemoteIcon(
            url = AssetLinks.BACK,
            size = 24.dp,
            modifier = if (rotated) Modifier.rotate(180f) else Modifier,
            contentDescription = description
        )
    }
}

/** Nút "Đọc thử": viên thuốc xanh đen, chữ bên trái, phần trắng bên phải (theo Figma). */
@Composable
private fun TrialButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(150.dp, 42.dp)
            .clip(CircleShape)
            .background(RecNavy)
            .clickable(onClick = onClick)
    ) {
        Text(
            text = "Đọc thử",
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            maxLines = 1,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 20.dp)
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 3.dp)
                .size(66.dp, 36.dp)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}