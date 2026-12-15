package com.example.cuoi_ki.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.example.cuoi_ki.data.model.GenreDto
import com.example.cuoi_ki.ui.components.AssetLinks
import com.example.cuoi_ki.ui.components.RemoteIcon

/**
 * Màn hình Tìm kiếm & Bộ lọc nhanh (Khớp 100% với Frame "Tìm kiếm" 1:2014 trên Figma của Partner)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchOverlayScreen(
    recentSearches: List<String>,
    genres: List<GenreDto>,
    onSearchQueryRecord: (String) -> Unit,
    filterResults: (query: String, genre: String?, readingStatus: String?) -> List<Comic>,
    onComicClick: (Comic) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    var selectedGenre by remember { mutableStateOf<String?>(null) }
    var selectedStatus by remember { mutableStateOf<String?>(null) } // "READING" | "READ"

    val results = remember(query, selectedGenre, selectedStatus, genres) {
        filterResults(query, selectedGenre, selectedStatus)
    }

    val hotKeywords = listOf("Máu lạnh", "Hiệp Sĩ", "Chainsaw Man", "Neverland")

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to Color(0xF2060822),
                    0.6f to Color(0xEB0A112C),
                    1f to Color(0xE6182088)
                )
            )
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
    ) {
        Spacer(modifier = Modifier.height(14.dp))

        // Thanh nhập tìm kiếm + nút đóng X (theo Figma 71:104)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = 0.7f))
                    .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RemoteIcon(url = AssetLinks.SEARCH, size = 18.dp)
                Spacer(modifier = Modifier.width(10.dp))
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                    cursorBrush = SolidColor(Color.White),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearchQueryRecord(query) }),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (query.isEmpty()) {
                                Text("Tìm kiếm tên truyện, tác giả...", color = Color(0xFF828282), fontSize = 13.sp)
                            }
                            inner()
                        }
                    }
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.15f))
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Close, contentDescription = "Đóng", tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 18.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (recentSearches.isNotEmpty()) {
                item {
                    Text("Gần đây", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        recentSearches.forEach { item ->
                            SearchPill(
                                text = item,
                                bgColor = Color.Black.copy(alpha = 0.65f),
                                isSelected = query.equals(item, ignoreCase = true),
                                onClick = { query = item }
                            )
                        }
                    }
                }
            }

            item {
                Text("Nhiều người tìm kiếm", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    hotKeywords.forEach { kw ->
                        SearchPill(
                            text = kw,
                            bgColor = Color.Black.copy(alpha = 0.65f),
                            isSelected = query.equals(kw, ignoreCase = true),
                            onClick = {
                                query = kw
                                onSearchQueryRecord(kw)
                            }
                        )
                    }
                }
            }

            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Bộ lọc nhanh", color = Color(0xFFFFE347), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(Icons.Default.FilterList, contentDescription = null, tint = Color(0xFFFFE347))
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text("Trạng thái", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SearchPill(
                        text = "Đang đọc",
                        bgColor = Color(0xFF3D36FF).copy(alpha = 0.35f),
                        isSelected = selectedStatus == "READING",
                        onClick = { selectedStatus = if (selectedStatus == "READING") null else "READING" }
                    )
                    SearchPill(
                        text = "Đã đọc",
                        bgColor = Color(0xFFFFE347).copy(alpha = 0.45f),
                        isSelected = selectedStatus == "READ",
                        onClick = { selectedStatus = if (selectedStatus == "READ") null else "READ" }
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text("Thể loại:", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))

                val displayGenres = genres.ifEmpty {
                    listOf(
                        GenreDto(1, "Phiêu lưu", "#26CA41"),
                        GenreDto(2, "Hành động", "#BE2525"),
                        GenreDto(3, "Manhwa", "#FFEA00"),
                        GenreDto(4, "Siêu nhiên", "#0095FF"),
                        GenreDto(5, "Webtoon", "#FF00B2"),
                        GenreDto(6, "Shounen", "#8F5D5D"),
                        GenreDto(7, "Fantasy", "#AF39E6")
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    displayGenres.forEach { g ->
                        SearchPill(
                            text = g.name,
                            bgColor = g.toComposeColor().copy(alpha = 0.35f),
                            isSelected = selectedGenre == g.name,
                            onClick = { selectedGenre = if (selectedGenre == g.name) null else g.name }
                        )
                    }
                }
            }

            item {
                Text(
                    text = "Kết quả (${results.size})",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            items(results, key = { it.id }) { comic ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF111827).copy(alpha = 0.85f))
                        .clickable {
                            if (query.isNotBlank()) onSearchQueryRecord(query)
                            onComicClick(comic)
                        }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AsyncImage(
                        model = comic.coverUrl,
                        contentDescription = comic.title,
                        modifier = Modifier
                            .size(52.dp, 70.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.1f)),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = comic.title,
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Lượt thích: ${comic.likes}",
                            color = Color(0xFFFF5151),
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchPill(
    text: String,
    bgColor: Color,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(15.dp))
            .background(if (isSelected) bgColor.copy(alpha = 0.9f) else bgColor)
            .border(
                width = if (isSelected) 1.5.dp else 0.5.dp,
                color = if (isSelected) Color(0xFFFFE347) else Color.White.copy(alpha = 0.2f),
                shape = RoundedCornerShape(15.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(text = text, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}
