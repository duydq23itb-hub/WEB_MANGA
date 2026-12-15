package com.example.cuoi_ki.ui.admin

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.example.cuoi_ki.data.model.ChapterDto
import com.example.cuoi_ki.data.model.ComicDto
import com.example.cuoi_ki.data.model.CommentDto
import com.example.cuoi_ki.data.model.ProfileDto

/**
 * Màn hình Quản trị Admin toàn diện (Khớp thiết kế Figma Frames 317:23 & 317:95 "Management")
 * Hỗ trợ đầy đủ CRUD:
 * - Users: Bảng 4 cột (Username | Email | Role | Action) + Tìm kiếm + Phân quyền + Xóa tài khoản
 * - Comics: Thêm / Sửa / Xóa truyện + Chọn ảnh bìa trực tiếp từ máy + Đổi trạng thái ONGOING/COMPLETED + Hero Banner
 * - Chapters & Audio: Chọn truyện -> Xem danh sách chương -> Thêm / Sửa / Xóa chương + Chọn file MP3 từ máy hoặc nhập kịch bản TTS
 * - Comments: Tìm kiếm / lọc & xóa bình luận vi phạm
 */
@Composable
fun AdminManagementScreen(
    users: List<ProfileDto>,
    comics: List<ComicDto>,
    comments: List<CommentDto>,
    statusMessage: String?,
    onBackClick: () -> Unit,
    onToggleUserRole: (ProfileDto) -> Unit,
    onCreateComic: (title: String, author: String, folder: String, description: String) -> Unit,
    onDeleteComic: (Int) -> Unit,
    onAddChapter: (comicId: Int, chapterNumber: Int, textContent: String, audioUrl: String) -> Unit,
    onDeleteComment: (Int) -> Unit,
    modifier: Modifier = Modifier,
    currentUserId: String? = null,
    chaptersByComicId: Map<Int, List<ChapterDto>> = emptyMap(),
    onSelectComicForChapters: (Int) -> Unit = {},
    onDeleteUser: (String) -> Unit = {},
    onCreateComicWithCover: ((title: String, author: String, folder: String, description: String, coverUri: Uri?) -> Unit)? = null,
    onUpdateComic: ((comicId: Int, title: String, author: String, description: String, status: String, isHeroBanner: Boolean, coverUri: Uri?) -> Unit)? = null,
    onSaveChapterWithAudio: ((comicId: Int, chapterNumber: Int, textContent: String, audioUrl: String, audioUri: Uri?, isEdit: Boolean) -> Unit)? = null,
    onDeleteChapter: ((comicId: Int, chapterNumber: Int) -> Unit)? = null
) {
    // null = Menu chính Management (317:23); "USERS" | "COMICS" | "CHAPTERS" | "COMMENTS"
    var subScreen by remember { mutableStateOf<String?>(null) }

    var searchQuery by remember { mutableStateOf("") }
    var showAddComicDialog by remember { mutableStateOf(false) }
    var editingComic by remember { mutableStateOf<ComicDto?>(null) }
    var confirmingDeleteComic by remember { mutableStateOf<ComicDto?>(null) }

    var selectedChapterComicId by remember(comics) {
        mutableIntStateOf(comics.firstOrNull { it.id == 8 }?.id ?: comics.firstOrNull()?.id ?: 8)
    }
    var showChapterDialog by remember { mutableStateOf(false) }
    var editingChapter by remember { mutableStateOf<ChapterDto?>(null) }

    LaunchedEffect(subScreen, selectedChapterComicId) {
        if (subScreen == "CHAPTERS") {
            onSelectComicForChapters(selectedChapterComicId)
        }
    }

    val bgBrush = Brush.verticalGradient(
        0f to Color(0xFF111827),
        0.35f to Color(0xFF111827),
        1f to Color(0xFF3D578D)
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(bgBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp)
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0A112C))
                    .clickable {
                        searchQuery = ""
                        if (subScreen == null) onBackClick() else subScreen = null
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại", tint = Color.White)
            }
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = "Management",
                color = Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold
            )
        }

        if (!statusMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = statusMessage,
                color = Color(0xFFFFE347),
                fontSize = 13.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF0A112C))
                    .padding(10.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        when (subScreen) {
            null -> {
                val menuItems = listOf(
                    "Users (${users.size})" to "USERS",
                    "Comic (${comics.size})" to "COMICS",
                    "Comment (${comments.size})" to "COMMENTS",
                    "Chapters & Audio" to "CHAPTERS"
                )
                menuItems.forEach { (label, target) ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(72.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0x5E4D3E3E))
                            .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(14.dp))
                            .clickable {
                                searchQuery = ""
                                subScreen = target
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = Color(0xFF9DABE0),
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

            "USERS" -> {
                Text("Users", color = Color(0xFF9DABE0), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(10.dp))

                AdminSearchBar(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = "Tìm username hoặc email..."
                )
                Spacer(modifier = Modifier.height(10.dp))

                // Bảng 4 cột khớp Figma 317:95: Username | Email | Role | Action
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
                        .background(Color(0xFF1D2B53))
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Username", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.weight(1.1f))
                    Text("Email", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.weight(1.5f))
                    Text("Role", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.width(64.dp))
                    Text("Action", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.width(44.dp))
                }

                val filteredUsers = remember(users, searchQuery) {
                    if (searchQuery.isBlank()) users
                    else users.filter {
                        it.username.contains(searchQuery, ignoreCase = true) ||
                            it.email.contains(searchQuery, ignoreCase = true)
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp)
                ) {
                    items(filteredUsers, key = { it.id }) { u ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF0A112C))
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = u.username,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1.1f)
                            )
                            Text(
                                text = u.email,
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1.5f)
                                    .padding(end = 6.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .width(64.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(
                                        if (u.role == "ADMIN") Color(0xFFF5C518) else Color(0xFF3A3F50)
                                    )
                                    .clickable { onToggleUserRole(u) }
                                    .padding(vertical = 5.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = u.role,
                                    color = if (u.role == "ADMIN") Color(0xFF0A112C) else Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            }
                            Box(
                                modifier = Modifier.width(44.dp),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                val isSelf = currentUserId != null && u.id == currentUserId
                                IconButton(
                                    onClick = { onDeleteUser(u.id) },
                                    enabled = !isSelf,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Xóa user",
                                        tint = if (isSelf) Color.White.copy(alpha = 0.2f) else Color(0xFFFF5151),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            "COMICS" -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Comic", color = Color(0xFF9DABE0), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Button(
                        onClick = { showAddComicDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15991B))
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add")
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))

                AdminSearchBar(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = "Tìm tên truyện hoặc tác giả..."
                )
                Spacer(modifier = Modifier.height(10.dp))

                val filteredComics = remember(comics, searchQuery) {
                    if (searchQuery.isBlank()) comics
                    else comics.filter {
                        it.title.contains(searchQuery, ignoreCase = true) ||
                            it.author.contains(searchQuery, ignoreCase = true)
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(filteredComics, key = { it.id }) { c ->
                        val uiComic = c.toUiComic()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF0A112C))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = uiComic.coverUrl,
                                contentDescription = c.title,
                                modifier = Modifier
                                    .size(48.dp, 64.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.White.copy(alpha = 0.1f)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = c.title,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${c.author} • ${c.totalChapters} chương",
                                    color = Color.White.copy(alpha = 0.72f),
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = "${c.status} • ⭐ ${c.rating} • 👁 ${c.viewCount}",
                                    color = Color(0xFFF5C518),
                                    fontSize = 11.sp
                                )
                            }
                            IconButton(onClick = { editingComic = c }) {
                                Icon(Icons.Default.Edit, contentDescription = "Sửa truyện", tint = Color(0xFF60A5FA))
                            }
                            IconButton(onClick = { confirmingDeleteComic = c }) {
                                Icon(Icons.Default.Delete, contentDescription = "Xóa truyện", tint = Color(0xFFFF5151))
                            }
                        }
                    }
                }
            }

            "CHAPTERS" -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Chương & Audio",
                        color = Color(0xFF9DABE0),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Button(
                        onClick = {
                            editingChapter = null
                            showChapterDialog = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15991B))
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Thêm Chương")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Chọn bộ truyện để quản lý chương & file âm thanh:",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    comics.forEach { c ->
                        val selected = c.id == selectedChapterComicId
                        FilterChip(
                            selected = selected,
                            onClick = {
                                selectedChapterComicId = c.id
                                onSelectComicForChapters(c.id)
                            },
                            label = {
                                Text(
                                    text = "#${c.id} ${c.title}",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(0xFFF5C518),
                                selectedLabelColor = Color(0xFF0A112C),
                                containerColor = Color(0xFF0A112C),
                                labelColor = Color.White
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                val chapters = chaptersByComicId[selectedChapterComicId].orEmpty()

                if (chapters.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Chưa có dữ liệu chương hoặc đang tải...",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 14.sp
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(chapters, key = { "${it.comicId}_${it.chapterNumber}" }) { ch ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFF0A112C))
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "Chương ${ch.chapterNumber}",
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        val hasMp3 = ch.audioUrl.isNotBlank()
                                        Text(
                                            text = if (hasMp3) "MP3 Audio" else "Giọng đọc TTS",
                                            color = if (hasMp3) Color(0xFF26CA41) else Color(0xFFF5C518),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    if (ch.textContent.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = ch.textContent,
                                            color = Color.White.copy(alpha = 0.72f),
                                            fontSize = 12.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        editingChapter = ch
                                        showChapterDialog = true
                                    }
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Sửa chương", tint = Color(0xFF60A5FA))
                                }
                                if (onDeleteChapter != null) {
                                    IconButton(onClick = { onDeleteChapter(ch.comicId, ch.chapterNumber) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Xóa chương", tint = Color(0xFFFF5151))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            "COMMENTS" -> {
                Text("Comment", color = Color(0xFF9DABE0), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(10.dp))

                AdminSearchBar(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = "Lọc theo người dùng hoặc nội dung..."
                )
                Spacer(modifier = Modifier.height(10.dp))

                val filteredComments = remember(comments, searchQuery) {
                    if (searchQuery.isBlank()) comments
                    else comments.filter {
                        it.userName.contains(searchQuery, ignoreCase = true) ||
                            it.content.contains(searchQuery, ignoreCase = true)
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(filteredComments, key = { it.id }) { cm ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF0A112C))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${cm.userName} (Truyện #${cm.comicId} - Chap ${cm.chapterNumber})",
                                    color = Color(0xFFFFE347),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = cm.content,
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${cm.createdAtText} • 👍 ${cm.likes}  👎 ${cm.dislikes}",
                                    color = Color.White.copy(alpha = 0.55f),
                                    fontSize = 11.sp
                                )
                            }
                            IconButton(onClick = { onDeleteComment(cm.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Xóa", tint = Color(0xFFFF5151))
                            }
                        }
                    }
                }
            }
        }
    }

    // Dialog Thêm hoặc Chỉnh sửa Truyện (kèm chọn ảnh bìa từ máy)
    if (showAddComicDialog || editingComic != null) {
        val target = editingComic
        var title by remember(target) { mutableStateOf(target?.title.orEmpty()) }
        var author by remember(target) { mutableStateOf(target?.author.orEmpty()) }
        var folder by remember(target) { mutableStateOf(target?.folder.orEmpty()) }
        var desc by remember(target) { mutableStateOf(target?.description.orEmpty()) }
        var status by remember(target) { mutableStateOf(target?.status ?: "ONGOING") }
        var isHero by remember(target) { mutableStateOf(target?.isHeroBanner ?: false) }
        var pickedCoverUri by remember(target) { mutableStateOf<Uri?>(null) }

        val coverPicker = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia()
        ) { uri ->
            if (uri != null) pickedCoverUri = uri
        }

        AlertDialog(
            onDismissRequest = {
                showAddComicDialog = false
                editingComic = null
            },
            title = { Text(if (target == null) "Thêm truyện mới" else "Chỉnh sửa truyện #${target.id}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Tên truyện") })
                    OutlinedTextField(value = author, onValueChange = { author = it }, label = { Text("Tác giả") })
                    if (target == null) {
                        OutlinedTextField(value = folder, onValueChange = { folder = it }, label = { Text("Thư mục ảnh bucket") })
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = status == "ONGOING",
                                onClick = { status = "ONGOING" },
                                label = { Text("Đang ra (ONGOING)") }
                            )
                            FilterChip(
                                selected = status == "COMPLETED",
                                onClick = { status = "COMPLETED" },
                                label = { Text("Hoàn thành") }
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Hiển thị trên Hero Banner trang chủ", fontSize = 13.sp)
                            Switch(checked = isHero, onCheckedChange = { isHero = it })
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            coverPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Image, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            if (pickedCoverUri != null) "Đã chọn ảnh bìa mới từ máy"
                            else "Chọn ảnh bìa từ thư viện máy"
                        )
                    }

                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text("Mô tả nội dung") },
                        minLines = 3
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (target == null) {
                            if (onCreateComicWithCover != null) {
                                onCreateComicWithCover(title, author, folder, desc, pickedCoverUri)
                            } else {
                                onCreateComic(title, author, folder, desc)
                            }
                        } else {
                            onUpdateComic?.invoke(target.id, title, author, desc, status, isHero, pickedCoverUri)
                        }
                        showAddComicDialog = false
                        editingComic = null
                    }
                ) { Text("Lưu") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showAddComicDialog = false
                        editingComic = null
                    }
                ) { Text("Hủy") }
            }
        )
    }

    // Dialog Xác nhận xóa truyện (tránh bấm nhầm)
    confirmingDeleteComic?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmingDeleteComic = null },
            title = { Text("Xác nhận xóa truyện") },
            text = { Text("Bạn có chắc chắn muốn xóa bộ truyện \"${target.title}\" cùng toàn bộ chương liên quan?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteComic(target.id)
                        confirmingDeleteComic = null
                    }
                ) { Text("Xóa", color = Color(0xFFFF5151), fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingDeleteComic = null }) { Text("Hủy") }
            }
        )
    }

    // Dialog Thêm / Sửa Chương & File Audio MP3 / Kịch bản TTS
    if (showChapterDialog) {
        val targetChap = editingChapter
        val nextSuggestedChap = (chaptersByComicId[selectedChapterComicId]?.maxOfOrNull { it.chapterNumber } ?: 0) + 1
        var comicIdText by remember(targetChap, selectedChapterComicId) {
            mutableStateOf((targetChap?.comicId ?: selectedChapterComicId).toString())
        }
        var chapNumText by remember(targetChap, nextSuggestedChap) {
            mutableStateOf((targetChap?.chapterNumber ?: nextSuggestedChap).toString())
        }
        var textContent by remember(targetChap) { mutableStateOf(targetChap?.textContent.orEmpty()) }
        var audioUrl by remember(targetChap) { mutableStateOf(targetChap?.audioUrl.orEmpty()) }
        var pickedAudioUri by remember(targetChap) { mutableStateOf<Uri?>(null) }

        val audioPicker = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.GetContent()
        ) { uri ->
            if (uri != null) pickedAudioUri = uri
        }

        AlertDialog(
            onDismissRequest = {
                showChapterDialog = false
                editingChapter = null
            },
            title = {
                Text(
                    if (targetChap == null) "Thêm Chương & Audio"
                    else "Chỉnh sửa Chương ${targetChap.chapterNumber}"
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = comicIdText,
                        onValueChange = { comicIdText = it },
                        enabled = targetChap == null,
                        label = { Text("ID Truyện") }
                    )
                    OutlinedTextField(
                        value = chapNumText,
                        onValueChange = { chapNumText = it },
                        enabled = targetChap == null,
                        label = { Text("Số chương") }
                    )
                    OutlinedTextField(
                        value = textContent,
                        onValueChange = { textContent = it },
                        label = { Text("Nội dung chữ / Kịch bản đọc TTS Tiếng Việt") },
                        minLines = 3
                    )
                    OutlinedButton(
                        onClick = { audioPicker.launch("audio/*") },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.AudioFile, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            if (pickedAudioUri != null) "Đã chọn file Audio từ máy"
                            else "Chọn file MP3/WAV từ máy"
                        )
                    }
                    OutlinedTextField(
                        value = audioUrl,
                        onValueChange = { audioUrl = it },
                        label = { Text("Hoặc dán link MP3 trực tiếp (tùy chọn)") }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val cid = comicIdText.toIntOrNull() ?: selectedChapterComicId
                        val cnum = chapNumText.toIntOrNull() ?: 1
                        if (onSaveChapterWithAudio != null) {
                            onSaveChapterWithAudio(
                                cid,
                                cnum,
                                textContent,
                                audioUrl,
                                pickedAudioUri,
                                targetChap != null
                            )
                        } else {
                            onAddChapter(cid, cnum, textContent, audioUrl)
                        }
                        showChapterDialog = false
                        editingChapter = null
                    }
                ) { Text("Lưu") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showChapterDialog = false
                        editingChapter = null
                    }
                ) { Text("Hủy") }
            }
        )
    }
}

@Composable
private fun AdminSearchBar(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder, color = Color.White.copy(alpha = 0.5f), fontSize = 13.sp) },
        leadingIcon = {
            Icon(Icons.Default.Search, contentDescription = null, tint = Color.White.copy(alpha = 0.7f))
        },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            focusedContainerColor = Color(0xFF0A112C),
            unfocusedContainerColor = Color(0xFF0A112C),
            focusedBorderColor = Color(0xFF9DABE0),
            unfocusedBorderColor = Color.White.copy(alpha = 0.18f)
        ),
        modifier = Modifier.fillMaxWidth()
    )
}
