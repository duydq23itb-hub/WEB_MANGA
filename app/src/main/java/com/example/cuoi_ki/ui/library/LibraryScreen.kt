package com.example.cuoi_ki.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.example.cuoi_ki.data.local.OfflineChapterRecord
import com.example.cuoi_ki.data.model.TranslatorGroupDto
import com.example.cuoi_ki.ui.components.AssetLinks
import com.example.cuoi_ki.ui.components.RemoteIcon
import com.example.cuoi_ki.ui.detail.DetailTabs
import com.example.cuoi_ki.ui.home.Comic
import com.example.cuoi_ki.ui.home.sampleComics

// ---------------- Model (sau này backend trả về đúng dạng này) ----------------

/** Một dòng ở tab GẦN ĐÂY / YÊU THÍCH. */
data class RecentEntry(
    val comic: Comic,
    val statusText: String,      // chữ màu tím: "Đã có bản full", "Đã cập nhập 1 chap mới"...
    val readAgoText: String,     // "Đã đọc 1 ngày trước"
    val chapterNumber: Int       // chương đọc tiếp (hiện ở nút "Đọc tiếp #181")
)

/** Một dòng ở tab THEO DÕI > TRUYỆN. */
data class FollowEntry(
    val comic: Comic,
    val updateText: String,      // "Đã cập nhật 6 ngày trước"
    val hasNewUpdate: Boolean,   // true -> chữ tím, false -> chữ xám
    val notifyOn: Boolean        // bật / tắt chuông thông báo
)

// ---------------- Dữ liệu mẫu (nhập tay, sau này thay bằng dữ liệu từ Supabase) ----------------

private fun comicById(id: Int): Comic = sampleComics.first { it.id == id }

val sampleRecent = listOf(
    RecentEntry(comicById(2), "Đã có bản full", "Đã đọc 1 ngày trước", 181),
    RecentEntry(comicById(8), "Đã cập nhập 1 chap mới", "Đã đọc 2 tuần trước", 40),
    RecentEntry(comicById(9), "Đã cập nhập 2 chap mới", "Đã đọc 3 tuần trước", 46)
)

val sampleFavorites = listOf(
    RecentEntry(comicById(8), "Đã cập nhập 1 chap mới", "Đã đọc 2 tuần trước", 40)
)

val sampleFollows = listOf(
    FollowEntry(comicById(9), "Đã cập nhật 6 ngày trước", hasNewUpdate = false, notifyOn = false),
    FollowEntry(comicById(8), "Đã cập nhật 1 ngày trước", hasNewUpdate = true, notifyOn = true)
)

// ---------------- Link icon (tên tạm, bạn upload lên bucket icon rồi đổi sau) ----------------

private val ICON_BELL = AssetLinks.asset("ic_bell.png")            // chuông tím đầy
private val ICON_BELL_OFF = AssetLinks.asset("ic_bell_off.png")    // chuông gạch chéo

// ---------------- Màu / kích thước theo Figma ----------------

private val ScreenDark = Color(0xFF111827)
private val ScreenBlue = Color(0xFF3D578D)
private val ItemFill = Color(0xFF0A112C)         // Fill 0A112C
private val ButtonFill = Color(0xFF3A3F50)       // Fill 3A3F50
private val ButtonStroke = Color(0xFF828282)     // Stroke 828282
private val ChapterGray = Color(0xFF6F6F6F)      // chữ "#181"
private val PurpleText = Color(0xFFA824BF)
private val ReadGray = Color(0xFF8A8F9C)

// Máy thật rộng hơn khung Figma (375) nên tăng kích thước một chút cho đúng tỉ lệ
private val ItemHeight = 84.dp          // chiều cao mỗi khung truyện
private val CoverWidth = 88.dp
private val ItemGap = 22.dp             // khoảng cách giữa các khung
private val ButtonWidth = 76.dp
private val ButtonHeight = 46.dp

private val BackgroundBrush = Brush.verticalGradient(
    0f to ScreenDark,
    0.34f to ScreenDark,
    1f to ScreenBlue
)

/** Cắt phần đệm thừa trên/dưới của font để các dòng chữ sát nhau đúng như thiết kế. */
private val TightLines = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.Both
)

private val libraryTabs = listOf("GẦN ĐÂY", "THEO DÕI", "YÊU THÍCH", "TẢI VỀ")
private val followSubTabs = listOf("TRUYỆN", "NHÓM DỊCH")

// ---------------- Bản bọc tạm: giữ dữ liệu mẫu trong bộ nhớ ----------------
// Khi làm backend: thay recent / favorites / follows bằng dữ liệu từ ViewModel / Supabase,
// còn LibraryScreenContent bên dưới giữ nguyên.

@Composable
fun LibraryScreen(
    modifier: Modifier = Modifier,
    onComicClick: (Comic) -> Unit = {},
    onContinueClick: (Comic, Int) -> Unit = { _, _ -> }
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var followSubTab by rememberSaveable { mutableIntStateOf(0) }

    val follows = remember {
        mutableStateListOf<FollowEntry>().apply { addAll(sampleFollows) }
    }

    LibraryScreenContent(
        selectedTab = selectedTab,
        onTabChange = { selectedTab = it },
        followSubTab = followSubTab,
        onFollowSubTabChange = { followSubTab = it },
        recent = sampleRecent,
        favorites = sampleFavorites,
        follows = follows,
        onComicClick = onComicClick,
        onContinueClick = { entry -> onContinueClick(entry.comic, entry.chapterNumber) },
        onToggleNotify = { entry ->
            val index = follows.indexOfFirst { it.comic.id == entry.comic.id }
            if (index >= 0) follows[index] = follows[index].copy(notifyOn = !follows[index].notifyOn)
        },
        modifier = modifier
    )
}

// ---------------- Giao diện thuần (không giữ dữ liệu, backend dùng lại nguyên) ----------------

@Composable
fun LibraryScreenContent(
    selectedTab: Int,
    onTabChange: (Int) -> Unit,
    followSubTab: Int,
    onFollowSubTabChange: (Int) -> Unit,
    recent: List<RecentEntry>,
    favorites: List<RecentEntry>,
    follows: List<FollowEntry>,
    onComicClick: (Comic) -> Unit,
    onContinueClick: (RecentEntry) -> Unit,
    onToggleNotify: (FollowEntry) -> Unit,
    modifier: Modifier = Modifier,
    followedGroups: List<TranslatorGroupDto> = emptyList(),
    onGroupClick: (TranslatorGroupDto) -> Unit = {},
    downloadedChapters: List<OfflineChapterRecord> = emptyList(),
    onOpenDownloaded: (OfflineChapterRecord) -> Unit = {},
    onListenDownloaded: (OfflineChapterRecord) -> Unit = {},
    onDeleteDownloaded: (OfflineChapterRecord) -> Unit = {}
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundBrush)
            .statusBarsPadding()
    ) {
        // Tiêu đề
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                text = "THƯ VIỆN CỦA TÔI",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 32.dp)
            )
        }

        // Thanh tab: dùng lại DetailTabs của màn chi tiết, kéo full chiều ngang
        DetailTabs(
            selected = selectedTab,
            onSelect = onTabChange,
            titles = libraryTabs,
            horizontalPadding = 0.dp
        )

        when (selectedTab) {
            0 -> RecentList(
                entries = recent,
                onComicClick = onComicClick,
                onContinueClick = onContinueClick
            )

            1 -> {
                DetailTabs(
                    selected = followSubTab,
                    onSelect = onFollowSubTabChange,
                    titles = followSubTabs,
                    horizontalPadding = 0.dp
                )
                if (followSubTab == 0) {
                    FollowList(
                        entries = follows,
                        onComicClick = onComicClick,
                        onToggleNotify = onToggleNotify
                    )
                } else {
                    if (followedGroups.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Text(
                                text = "Chưa theo dõi nhóm dịch nào",
                                color = Color.White.copy(alpha = 0.7f),
                                fontSize = 14.sp,
                                modifier = Modifier.padding(top = 32.dp)
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentPadding = PaddingValues(top = 12.dp, bottom = 140.dp),
                            verticalArrangement = Arrangement.spacedBy(ItemGap)
                        ) {
                            items(followedGroups, key = { it.id }) { grp ->
                                LibraryRow(
                                    coverUrl = grp.avatarUrl,
                                    title = grp.name,
                                    subtitle = grp.specialty.ifBlank { "Nhóm dịch trên DrawnRealm" },
                                    subtitleColor = PurpleText,
                                    caption = "${grp.followerCount} người theo dõi",
                                    onClick = { onGroupClick(grp) },
                                    trailing = {}
                                )
                            }
                        }
                    }
                }
            }

            2 -> RecentList(
                entries = favorites,
                onComicClick = onComicClick,
                onContinueClick = onContinueClick
            )

            else -> DownloadedList(
                records = downloadedChapters,
                onOpen = onOpenDownloaded,
                onListen = onListenDownloaded,
                onDelete = onDeleteDownloaded
            )
        }
    }
}

// ---------------- Danh sách: TẢI VỀ (Offline - Khớp Frame 57:507 trên Figma) ----------------

@Composable
private fun ColumnScope.DownloadedList(
    records: List<OfflineChapterRecord>,
    onOpen: (OfflineChapterRecord) -> Unit,
    onListen: (OfflineChapterRecord) -> Unit,
    onDelete: (OfflineChapterRecord) -> Unit
) {
    if (records.isEmpty()) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Chưa có truyện nào được tải về",
                color = Color.White.copy(alpha = 0.75f),
                fontSize = 15.sp
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
        contentPadding = PaddingValues(top = 12.dp, bottom = 140.dp),
        verticalArrangement = Arrangement.spacedBy(ItemGap)
    ) {
        items(records, key = { "${it.comicId}_${it.chapterNumber}" }) { rec ->
            LibraryRow(
                coverUrl = rec.coverUri,
                title = rec.comicTitle,
                subtitle = "Chương ${rec.chapterNumber} • Đã lưu Offline",
                subtitleColor = PurpleText,
                caption = if (rec.localPageUris.isNotEmpty()) "${rec.localPageUris.size} trang ảnh + Audio" else "Văn bản + Giọng đọc Offline",
                onClick = { onOpen(rec) }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFF5C518))
                            .clickable { onListen(rec) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Headphones,
                            contentDescription = "Nghe Offline",
                            tint = Color(0xFF0A112C),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    ContinueButton(
                        chapterNumber = rec.chapterNumber,
                        onClick = { onOpen(rec) }
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Xóa bản tải",
                        tint = Color(0xFFFF6B6B),
                        modifier = Modifier
                            .size(22.dp)
                            .clickable { onDelete(rec) }
                    )
                }
            }
        }
    }
}

// ---------------- Danh sách: GẦN ĐÂY / YÊU THÍCH ----------------

@Composable
private fun ColumnScope.RecentList(
    entries: List<RecentEntry>,
    onComicClick: (Comic) -> Unit,
    onContinueClick: (RecentEntry) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
        // đáy chừa chỗ cho thanh điều hướng
        contentPadding = PaddingValues(top = 12.dp, bottom = 140.dp),
        verticalArrangement = Arrangement.spacedBy(ItemGap)
    ) {
        items(entries, key = { it.comic.id }) { entry ->
            LibraryRow(
                coverUrl = entry.comic.coverUrl,
                title = entry.comic.title,
                subtitle = entry.statusText,
                subtitleColor = PurpleText,
                caption = entry.readAgoText,
                onClick = { onComicClick(entry.comic) }
            ) {
                ContinueButton(
                    chapterNumber = entry.chapterNumber,
                    onClick = { onContinueClick(entry) }
                )
            }
        }
    }
}

// ---------------- Danh sách: THEO DÕI > TRUYỆN ----------------

@Composable
private fun ColumnScope.FollowList(
    entries: List<FollowEntry>,
    onComicClick: (Comic) -> Unit,
    onToggleNotify: (FollowEntry) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
        contentPadding = PaddingValues(top = 12.dp, bottom = 140.dp),
        verticalArrangement = Arrangement.spacedBy(ItemGap)
    ) {
        items(entries, key = { it.comic.id }) { entry ->
            LibraryRow(
                coverUrl = entry.comic.coverUrl,
                title = entry.comic.title,
                subtitle = entry.updateText,
                subtitleColor = if (entry.hasNewUpdate) PurpleText else ReadGray,
                caption = null,
                onClick = { onComicClick(entry.comic) }
            ) {
                RemoteIcon(
                    url = if (entry.notifyOn) ICON_BELL else ICON_BELL_OFF,
                    size = 28.dp,
                    modifier = Modifier.clickable { onToggleNotify(entry) },
                    contentDescription = if (entry.notifyOn) "Tắt thông báo" else "Bật thông báo"
                )
            }
        }
    }
}

// ---------------- Một dòng truyện (bo góc 10, fill 0A112C) ----------------

@Composable
private fun LibraryRow(
    coverUrl: String,
    title: String,
    subtitle: String,
    subtitleColor: Color,
    caption: String?,
    onClick: () -> Unit,
    trailing: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(10.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(ItemHeight)
            // Drop shadow: x -4, y -4, blur 4, đen 25%
            .shadow(
                elevation = 4.dp,
                shape = shape,
                clip = false,
                ambientColor = Color.Black,
                spotColor = Color.Black
            )
            .clip(shape)
            .background(ItemFill)
            .clickable(onClick = onClick)
            // Inner shadow: x -4, y -4, blur 4, đen 25% -> hiện ở mép dưới và mép phải
            .drawWithContent {
                drawContent()
                val edge = 4.dp.toPx()
                val shadowColor = Color.Black.copy(alpha = 0.25f)
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, shadowColor),
                        startY = size.height - edge,
                        endY = size.height
                    ),
                    topLeft = Offset(0f, size.height - edge),
                    size = Size(size.width, edge)
                )
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, shadowColor),
                        startX = size.width - edge,
                        endX = size.width
                    ),
                    topLeft = Offset(size.width - edge, 0f),
                    size = Size(edge, size.height)
                )
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = coverUrl,
            contentDescription = title,
            modifier = Modifier
                .size(CoverWidth, ItemHeight)
                .background(Color.White.copy(alpha = 0.12f)),
            contentScale = ContentScale.Crop
        )

        Spacer(modifier = Modifier.width(16.dp))

        // 3 dòng chữ sát nhau: lineHeight cố định, không có khoảng đệm giữa các dòng
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = title,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                style = TextStyle(
                    fontSize = 16.sp,
                    lineHeight = 19.sp,
                    lineHeightStyle = TightLines
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = subtitleColor,
                fontWeight = FontWeight.SemiBold,
                style = TextStyle(
                    fontSize = 13.sp,
                    lineHeight = 17.sp,
                    lineHeightStyle = TightLines
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (caption != null) {
                Text(
                    text = caption,
                    color = ReadGray,
                    style = TextStyle(
                        fontSize = 13.sp,
                        lineHeight = 17.sp,
                        lineHeightStyle = TightLines
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        trailing()

        Spacer(modifier = Modifier.width(14.dp))
    }
}

/** Nút "Đọc tiếp #181": fill 3A3F50, stroke 828282 (1dp), bo góc 8. Đủ cao để không bị cụt chữ. */
@Composable
private fun ContinueButton(
    chapterNumber: Int,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(8.dp)
    Column(
        modifier = Modifier
            .size(ButtonWidth, ButtonHeight)
            .clip(shape)
            .background(ButtonFill)
            .border(1.dp, ButtonStroke, shape)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Đọc tiếp",
            color = Color.White,
            textAlign = TextAlign.Center,
            style = TextStyle(
                fontSize = 13.sp,
                lineHeight = 17.sp,
                lineHeightStyle = TightLines
            ),
            maxLines = 1
        )
        Text(
            text = "#$chapterNumber",
            color = ChapterGray,
            textAlign = TextAlign.Center,
            style = TextStyle(
                fontSize = 12.sp,
                lineHeight = 16.sp,
                lineHeightStyle = TightLines
            ),
            maxLines = 1
        )
    }
}