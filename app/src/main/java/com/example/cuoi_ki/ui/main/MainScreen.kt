package com.example.cuoi_ki.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.cuoi_ki.ui.detail.ComicDetailScreen
import com.example.cuoi_ki.ui.detail.TranslatorGroupScreen
import com.example.cuoi_ki.ui.home.HomeScreen
import com.example.cuoi_ki.ui.home.RecommendScreen
import com.example.cuoi_ki.ui.home.sampleComics
import com.example.cuoi_ki.ui.library.LibraryScreen
import com.example.cuoi_ki.ui.profile.ProfileScreen
import com.example.cuoi_ki.ui.profile.UserProfileSaver
import com.example.cuoi_ki.ui.profile.sampleProfile
import com.example.cuoi_ki.ui.reader.CommentScreen
import com.example.cuoi_ki.ui.reader.ReaderScreen

// TODO: lấy số chương thật của từng truyện (đang khớp với dữ liệu mẫu 43 chương)
private const val TOTAL_CHAPTERS = 43

/** Màn hình chính sau khi đăng nhập: nội dung từng tab + thanh điều hướng dưới. */
@Composable
fun MainScreen(
    onLogout: () -> Unit = {}
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    // Id truyện đang xem chi tiết (null = đang ở danh sách Trang chủ)
    var selectedComicId by rememberSaveable { mutableStateOf<Int?>(null) }
    // Số chương đang đọc (null = chưa đọc chương nào)
    var readingChapter by rememberSaveable { mutableStateOf<Int?>(null) }
    // Đang mở phần bình luận của chương
    var showComments by rememberSaveable { mutableStateOf(false) }
    // Đang xem màn Nhóm dịch (mở từ tên nhóm ở trang chi tiết truyện)
    var showGroup by rememberSaveable { mutableStateOf(false) }

    // Thông tin tài khoản (TODO: thay bằng dữ liệu từ ViewModel / Supabase)
    var profile by rememberSaveable(stateSaver = UserProfileSaver) { mutableStateOf(sampleProfile) }
    // Đang ở màn chỉnh sửa thông tin cá nhân
    var editingProfile by rememberSaveable { mutableStateOf(false) }

    val isReading = selectedTab == 0 && selectedComicId != null && readingChapter != null
    val isEditingProfile = selectedTab == 3 && editingProfile

    // Đang ở tab khác thì bấm Back sẽ về Trang chủ
    BackHandler(enabled = selectedTab != 0) { selectedTab = 0 }
    // Đang xem chi tiết truyện thì bấm Back sẽ về danh sách
    BackHandler(enabled = selectedTab == 0 && selectedComicId != null) { selectedComicId = null }
    // Đang đọc chương thì bấm Back sẽ về chi tiết truyện
    BackHandler(enabled = isReading) { readingChapter = null }
    // Đang xem bình luận thì bấm Back sẽ đóng bình luận
    BackHandler(enabled = isReading && showComments) { showComments = false }
    // Đang xem Nhóm dịch thì bấm Back sẽ về chi tiết truyện (đặt sau BackHandler chi tiết truyện để được ưu tiên)
    BackHandler(enabled = selectedTab == 0 && selectedComicId != null && showGroup) { showGroup = false }
    // Đang chỉnh sửa thông tin thì bấm Back sẽ về trang cá nhân (đặt sau cùng để được ưu tiên)
    BackHandler(enabled = isEditingProfile) { editingProfile = false }

    Box(modifier = Modifier.fillMaxSize()) {
        when (selectedTab) {
            0 -> {
                val comic = sampleComics.find { it.id == selectedComicId }
                val chapter = readingChapter
                if (comic == null) {
                    HomeScreen(onComicClick = { selectedComicId = it.id })
                } else if (showGroup) {
                    TranslatorGroupScreen(
                        onBackClick = { showGroup = false },
                        // Bấm truyện của nhóm: mở trang chi tiết truyện đó
                        onComicClick = {
                            selectedComicId = it.id
                            readingChapter = null
                            showGroup = false
                        }
                    )
                } else if (chapter != null) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        ReaderScreen(
                            comic = comic,
                            chapterNumber = chapter,
                            hasPrev = chapter > 1,
                            hasNext = chapter < TOTAL_CHAPTERS,
                            onBackClick = { readingChapter = null },
                            onPrevClick = { readingChapter = chapter - 1 },
                            onNextClick = { readingChapter = chapter + 1 },
                            onCommentClick = { showComments = true }
                        )

                        // Bình luận vẽ đè lên màn đọc, nên đóng lại vẫn giữ nguyên vị trí đang đọc
                        if (showComments) {
                            CommentScreen(
                                comic = comic,
                                chapterNumber = chapter,
                                onBackClick = { showComments = false }
                            )
                        }
                    }
                } else {
                    ComicDetailScreen(
                        comic = comic,
                        onBackClick = { selectedComicId = null },
                        onChapterClick = { readingChapter = it.number },
                        onComicClick = { selectedComicId = it.id },   // bấm truyện ở tab "Tương tự"
                        onGroupClick = { showGroup = true }           // bấm tên nhóm dịch
                    )
                }
            }
            1 -> RecommendScreen(
                // Bấm "Đọc thử": sang Trang chủ và mở thẳng chương 1 của truyện đó
                onReadClick = { comic ->
                    selectedComicId = comic.id
                    readingChapter = 1
                    showComments = false
                    showGroup = false
                    selectedTab = 0
                }
            )
            2 -> LibraryScreen(
                // Bấm vào truyện: sang Trang chủ và mở trang chi tiết truyện
                onComicClick = { comic ->
                    selectedComicId = comic.id
                    readingChapter = null
                    showComments = false
                    showGroup = false
                    selectedTab = 0
                },
                // Bấm "Đọc tiếp": sang Trang chủ và mở thẳng chương đó
                onContinueClick = { comic, chapter ->
                    selectedComicId = comic.id
                    readingChapter = chapter
                    showComments = false
                    showGroup = false
                    selectedTab = 0
                }
            )
            3 -> ProfileScreen(
                profile = profile,
                editing = editingProfile,
                onEditingChange = { editingProfile = it },
                // TODO: gọi API cập nhật thông tin; newPassword rỗng = không đổi mật khẩu
                onSave = { updated, _ -> profile = updated },
                onLogoutClick = {
                    editingProfile = false
                    onLogout()
                }
            )
        }

        // Ẩn thanh điều hướng khi đang đọc truyện hoặc đang chỉnh sửa thông tin
        if (!isReading && !isEditingProfile) {
            BottomNavBar(
                selectedIndex = selectedTab,
                onSelect = { index ->
                    // Bấm lại "Trang chủ" khi đang xem chi tiết thì quay về danh sách
                    if (index == 0 && selectedTab == 0) {
                        selectedComicId = null
                        readingChapter = null
                        showComments = false
                        showGroup = false
                    }
                    selectedTab = index
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 8.dp)
                    .padding(bottom = 4.dp)
            )
        }
    }
}