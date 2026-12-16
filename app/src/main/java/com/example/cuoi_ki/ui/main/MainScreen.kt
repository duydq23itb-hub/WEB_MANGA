package com.example.cuoi_ki.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.cuoi_ki.ui.admin.AdminManagementScreen
import com.example.cuoi_ki.ui.components.MiniAudioPlayerBar
import com.example.cuoi_ki.ui.detail.ComicDetailScreen
import com.example.cuoi_ki.ui.detail.TranslatorGroupScreenContent
import com.example.cuoi_ki.ui.detail.formatCount
import com.example.cuoi_ki.ui.home.HomeScreen
import com.example.cuoi_ki.ui.home.RecommendScreen
import com.example.cuoi_ki.ui.home.SearchOverlayScreen
import com.example.cuoi_ki.ui.library.LibraryScreenContent
import com.example.cuoi_ki.ui.profile.ProfileScreen
import com.example.cuoi_ki.ui.reader.CommentScreenContent
import com.example.cuoi_ki.ui.reader.CommentSort
import com.example.cuoi_ki.ui.reader.ReaderScreen
import com.example.cuoi_ki.viewmodel.AppViewModel
import java.util.Locale

/** Màn hình chính sau khi đăng nhập: tích hợp toàn bộ dữ liệu Supabase + Nghe truyện Audio + Admin. */
@Composable
fun MainScreen(
    onLogout: () -> Unit = {},
    appViewModel: AppViewModel = viewModel()
) {
    val uiState by appViewModel.uiState.collectAsStateWithLifecycle()
    val audioState by appViewModel.audioState.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var selectedComicId by rememberSaveable { mutableStateOf<Int?>(null) }
    var readingChapter by rememberSaveable { mutableStateOf<Int?>(null) }
    var showComments by rememberSaveable { mutableStateOf(false) }
    var replyingToId by rememberSaveable { mutableStateOf<Int?>(null) }
    var commentSort by rememberSaveable { mutableStateOf(CommentSort.TOP) }

    var showGroup by rememberSaveable { mutableStateOf(false) }
    var selectedGroupId by rememberSaveable { mutableStateOf<Int?>(null) }
    var showSearch by rememberSaveable { mutableStateOf(false) }
    var showAdmin by rememberSaveable { mutableStateOf(false) }
    var editingProfile by rememberSaveable { mutableStateOf(false) }

    var libraryTab by rememberSaveable { mutableIntStateOf(0) }
    var followSubTab by rememberSaveable { mutableIntStateOf(0) }

    val allComics = remember(uiState.comicsDto) { appViewModel.allUiComics() }

    LaunchedEffect(selectedComicId) {
        selectedComicId?.let { appViewModel.onViewComicDetail(it) }
    }

    LaunchedEffect(selectedComicId, readingChapter) {
        val cid = selectedComicId
        val chap = readingChapter
        if (cid != null && chap != null) {
            appViewModel.onOpenChapter(cid, chap)
        }
    }

    val isReading = selectedTab == 0 && selectedComicId != null && readingChapter != null
    val isEditingProfile = selectedTab == 3 && editingProfile

    // Thứ tự BackHandler (khai báo sau được ưu tiên xử lý trước)
    BackHandler(enabled = selectedTab != 0) { selectedTab = 0 }
    BackHandler(enabled = selectedTab == 0 && selectedComicId != null) { selectedComicId = null }
    BackHandler(enabled = isReading) { readingChapter = null }
    BackHandler(enabled = isReading && showComments) {
        if (replyingToId != null) replyingToId = null else showComments = false
    }
    BackHandler(enabled = showGroup) { showGroup = false }
    BackHandler(enabled = showSearch) { showSearch = false }
    BackHandler(enabled = isEditingProfile) { editingProfile = false }
    BackHandler(enabled = showAdmin) { showAdmin = false }

    if (showAdmin) {
        AdminManagementScreen(
            users = uiState.adminUsers,
            comics = uiState.comicsDto,
            comments = uiState.adminComments,
            statusMessage = uiState.adminStatusMessage,
            onBackClick = { showAdmin = false },
            onToggleUserRole = { appViewModel.adminToggleRole(it) },
            onCreateComic = { title, author, folder, desc ->
                appViewModel.adminCreateComic(title, author, folder, desc)
            },
            onDeleteComic = { appViewModel.adminDeleteComic(it) },
            onAddChapter = { cid, cnum, text, audio ->
                appViewModel.adminAddChapter(cid, cnum, text, audio)
            },
            onDeleteComment = { appViewModel.adminDeleteComment(it) },
            currentUserId = uiState.profileDto?.id,
            chaptersByComicId = uiState.chaptersByComicId,
            onSelectComicForChapters = { appViewModel.ensureChaptersLoaded(it) },
            onDeleteUser = { appViewModel.adminDeleteUser(it) },
            onCreateComicWithCover = { title, author, folder, desc, coverUri ->
                appViewModel.adminCreateComicWithCover(title, author, folder, desc, coverUri)
            },
            onUpdateComic = { cid, title, author, desc, status, isHero, coverUri ->
                appViewModel.adminUpdateComicFull(cid, title, author, desc, status, isHero, coverUri)
            },
            onSaveChapterWithAudio = { cid, cnum, text, audioUrl, audioUri, isEdit ->
                appViewModel.adminSaveChapterWithAudio(cid, cnum, text, audioUrl, audioUri, isEdit)
            },
            onDeleteChapter = { cid, cnum ->
                appViewModel.adminDeleteChapter(cid, cnum)
            }
        )
        return
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (selectedTab) {
            0 -> {
                val comic = allComics.find { it.id == selectedComicId }
                    ?: uiState.downloadedChapters.firstOrNull { it.comicId == selectedComicId }?.toUiComic()
                val chapter = readingChapter

                if (showGroup) {
                    val group = selectedGroupId?.let { gid ->
                        uiState.groupsDto.find { it.id == gid }
                    } ?: appViewModel.groupForComic(selectedComicId ?: 1)

                    val groupFollow = uiState.groupFollowById[group.id]
                    val groupComics = uiState.comicsDto
                        .filter { it.groupId == group.id || it.groupName.equals(group.name, ignoreCase = true) }
                        .map { it.toUiComic() }
                        .ifEmpty { allComics }

                    TranslatorGroupScreenContent(
                        name = group.name,
                        specialty = group.specialty,
                        description = group.description,
                        avatarUrl = group.avatarUrl.ifBlank { groupComics.firstOrNull()?.coverUrl.orEmpty() },
                        bannerUrl = group.bannerUrl.ifBlank { groupComics.firstOrNull()?.bannerUrl.orEmpty() },
                        comicCount = groupComics.size,
                        followerCount = group.followerCount,
                        likeCount = group.likeCount,
                        comics = groupComics,
                        isFollowing = groupFollow?.isFollowing == true,
                        isLiked = groupFollow?.isLiked == true,
                        onBackClick = { showGroup = false },
                        onFollowClick = { appViewModel.toggleFollowGroup(group) },
                        onLikeClick = { appViewModel.toggleLikeGroup(group) },
                        onComicClick = { clicked ->
                            selectedComicId = clicked.id
                            readingChapter = null
                            showGroup = false
                        }
                    )
                } else if (comic == null) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        HomeScreen(
                            heroComics = appViewModel.heroUiComics(),
                            trendingComics = appViewModel.trendingUiComics(),
                            favoriteComics = appViewModel.favoriteRankedUiComics(),
                            onComicClick = { selectedComicId = it.id },
                            onSearchClick = { showSearch = true }
                        )

                        if (showSearch) {
                            SearchOverlayScreen(
                                recentSearches = uiState.recentSearches,
                                genres = uiState.genresDto,
                                onSearchQueryRecord = { appViewModel.addRecentSearch(it) },
                                filterResults = { q, g, s -> appViewModel.searchComics(q, g, s) },
                                onComicClick = { clicked ->
                                    showSearch = false
                                    selectedComicId = clicked.id
                                },
                                onClose = { showSearch = false }
                            )
                        }
                    }
                } else if (chapter != null) {
                    val totalChapters = appViewModel.totalChaptersOf(comic.id)
                    val chapDto = uiState.chaptersByComicId[comic.id]?.find { it.chapterNumber == chapter }
                    val offlineRec = remember(uiState.downloadedChapters, comic.id, chapter) {
                        appViewModel.offlineRecordFor(comic.id, chapter)
                    }
                    val resolvedPages = offlineRec?.localPageUris?.takeIf { it.isNotEmpty() }
                        ?: chapDto?.pageUrls.orEmpty()
                    val resolvedText = offlineRec?.textContent?.takeIf { it.isNotBlank() }
                        ?: chapDto?.textContent.orEmpty()
                    val likeCountVal = chapDto?.likeCount
                        ?: appViewModel.comicDtoOf(comic.id)?.likeCount
                        ?: 0
                    val rootComments = remember(uiState.currentChapterComments, uiState.commentReactions) {
                        appViewModel.rootUiComments()
                    }
                    val totalCommentCount = uiState.currentChapterComments.size
                    val isLikedChapter = "${comic.id}_$chapter" in uiState.likedChaptersKey

                    Box(modifier = Modifier.fillMaxSize()) {
                        ReaderScreen(
                            comic = comic,
                            chapterNumber = chapter,
                            hasPrev = chapter > 1,
                            hasNext = chapter < totalChapters,
                            likeCountText = formatCount(likeCountVal),
                            commentCountText = totalCommentCount.toString(),
                            isLikedExternal = isLikedChapter,
                            cachedPageUrls = resolvedPages,
                            textContent = resolvedText,
                            isAudioPlaying = audioState.isVisible &&
                                audioState.isPlaying &&
                                audioState.comicId == comic.id &&
                                audioState.chapterNumber == chapter,
                            onToggleLike = { appViewModel.toggleLikeCurrentChapter(comic.id, chapter) },
                            onListenClick = { appViewModel.startListening(comic, chapter) },
                            onPagesDiscovered = { urls ->
                                appViewModel.onChapterPagesDiscovered(comic.id, chapter, urls)
                            },
                            onBackClick = { readingChapter = null },
                            onMenuClick = { readingChapter = null },
                            onPrevClick = {
                                replyingToId = null
                                readingChapter = chapter - 1
                            },
                            onNextClick = {
                                replyingToId = null
                                readingChapter = chapter + 1
                            },
                            onCommentClick = { showComments = true }
                        )

                        if (showComments) {
                            val sortedComments = when (commentSort) {
                                CommentSort.TOP -> rootComments.sortedByDescending { it.likes }
                                CommentSort.NEWEST -> rootComments.sortedByDescending { it.createdAt }
                            }
                            val replyingTarget = replyingToId?.let { rid ->
                                rootComments.find { it.id == rid }
                            }
                            val repliesList = replyingTarget?.let {
                                appViewModel.repliesForComment(it.id)
                            }.orEmpty()

                            CommentScreenContent(
                                comments = sortedComments,
                                totalCount = totalCommentCount,
                                sort = commentSort,
                                onSortChange = { commentSort = it },
                                onBackClick = {
                                    if (replyingToId != null) replyingToId = null
                                    else showComments = false
                                },
                                onSendComment = { text ->
                                    appViewModel.sendComment(
                                        comicId = comic.id,
                                        chapterNumber = chapter,
                                        content = text,
                                        parentCommentId = replyingTarget?.id
                                    )
                                },
                                onLikeClick = { c -> appViewModel.reactComment(c.id, "LIKE") },
                                onDislikeClick = { c -> appViewModel.reactComment(c.id, "DISLIKE") },
                                replyingTo = replyingTarget,
                                replies = repliesList,
                                onCloseReplies = { replyingToId = null },
                                onReplyClick = { c -> replyingToId = c.id }
                            )
                        }
                    }
                } else {
                    val comicDto = appViewModel.comicDtoOf(comic.id)
                    val progress = uiState.progressByComicId[comic.id]
                    val chaptersUi = remember(
                        comic.id,
                        uiState.chaptersByComicId[comic.id],
                        progress
                    ) {
                        appViewModel.uiChaptersFor(comic)
                    }
                    val continueChap = appViewModel.continueChapterFor(comic.id)
                    val downloadedSet = remember(uiState.downloadedChapters, comic.id) {
                        appViewModel.downloadedChapterNumbersFor(comic.id)
                    }
                    val downloadingSet = remember(uiState.downloadingChapterKeys, comic.id) {
                        appViewModel.downloadingChapterNumbersFor(comic.id)
                    }

                    ComicDetailScreen(
                        comic = comic,
                        author = comicDto?.author?.ifBlank { "Đang cập nhật" } ?: "Lee Hyeon Min",
                        groupName = comicDto?.groupName?.ifBlank { "Mirori Team" } ?: "Mirori Team",
                        rating = String.format(Locale.US, "%.1f", comicDto?.rating ?: 4.5),
                        description = comicDto?.description?.ifBlank { "Đang cập nhật nội dung..." }
                            ?: "Đang cập nhật nội dung...",
                        genres = appViewModel.genreChipsFor(comic.id),
                        externalChapters = chaptersUi,
                        isFavoriteExternal = progress?.isFavorite == true,
                        similarSections = appViewModel.similarSectionsFor(comic.id),
                        latestChapterOf = { appViewModel.latestChapterLabel(it) },
                        onBackClick = { selectedComicId = null },
                        onReadClick = { readingChapter = continueChap },
                        onListenClick = { appViewModel.startListening(comic, continueChap) },
                        onToggleFavorite = { appViewModel.toggleComicFavorite(comic.id) },
                        onToggleChapterBookmark = { chap ->
                            appViewModel.toggleChapterBookmark(comic.id, chap.number)
                        },
                        downloadedChapters = downloadedSet,
                        downloadingChapters = downloadingSet,
                        onDownloadChapterClick = { chap ->
                            appViewModel.toggleDownloadChapter(comic, chap.number)
                        },
                        userRating = uiState.userRatings[comic.id] ?: 0,
                        onRateComic = { stars ->
                            appViewModel.rateComic(comic.id, stars)
                        },
                        isComicLiked = comic.id in uiState.likedComicIds,
                        onToggleComicLike = {
                            appViewModel.toggleLikeComic(comic.id)
                        },
                        isCheckingChapters = comic.id in uiState.checkingChapterComicIds,
                        onChapterClick = { readingChapter = it.number },
                        onComicClick = { selectedComicId = it.id },
                        onGroupClick = {
                            selectedGroupId = comicDto?.groupId
                            showGroup = true
                        }
                    )
                }
            }

            1 -> RecommendScreen(
                comics = appViewModel.recommendedUiComics(),
                infoOf = { appViewModel.recommendInfoOf(it) },
                onReadClick = { comic ->
                    selectedComicId = comic.id
                    readingChapter = 1
                    showComments = false
                    showGroup = false
                    selectedTab = 0
                }
            )

            2 -> LibraryScreenContent(
                selectedTab = libraryTab,
                onTabChange = { libraryTab = it },
                followSubTab = followSubTab,
                onFollowSubTabChange = { followSubTab = it },
                recent = appViewModel.buildRecentEntries(),
                favorites = appViewModel.buildFavoriteEntries(),
                follows = appViewModel.buildFollowEntries(),
                followedGroups = appViewModel.buildFollowedGroups(),
                onComicClick = { comic ->
                    selectedComicId = comic.id
                    readingChapter = null
                    showComments = false
                    showGroup = false
                    selectedTab = 0
                },
                onContinueClick = { entry ->
                    selectedComicId = entry.comic.id
                    readingChapter = entry.chapterNumber
                    showComments = false
                    showGroup = false
                    selectedTab = 0
                },
                onToggleNotify = { entry ->
                    appViewModel.toggleComicNotify(entry.comic.id)
                },
                onGroupClick = { grp ->
                    selectedGroupId = grp.id
                    selectedComicId = null
                    readingChapter = null
                    showGroup = true
                    selectedTab = 0
                },
                downloadedChapters = uiState.downloadedChapters,
                onOpenDownloaded = { rec ->
                    selectedComicId = rec.comicId
                    readingChapter = rec.chapterNumber
                    showComments = false
                    showGroup = false
                    selectedTab = 0
                },
                onListenDownloaded = { rec ->
                    appViewModel.listenOfflineRecord(rec)
                },
                onDeleteDownloaded = { rec ->
                    appViewModel.removeOfflineChapter(rec)
                }
            )

            3 -> ProfileScreen(
                profile = uiState.userProfile,
                editing = editingProfile,
                onEditingChange = { editingProfile = it },
                onSave = { updated, newPassword ->
                    appViewModel.updateProfile(updated, newPassword)
                },
                onLogoutClick = {
                    editingProfile = false
                    onLogout()
                },
                statusMessage = uiState.profileMessage,
                isAdmin = uiState.profileDto?.role == "ADMIN",
                onOpenAdminClick = {
                    appViewModel.loadAdminDashboard()
                    showAdmin = true
                },
                onPickAvatarUri = { uri -> appViewModel.uploadAvatarFromUri(uri) },
                onCaptureAvatarBitmap = { bmp -> appViewModel.uploadAvatarFromBitmap(bmp) },
                onRemoveAvatar = { appViewModel.removeAvatar() }
            )
        }

        // Thanh Mini Audio Player nổi (hiện khi đang Nghe truyện ở bất kỳ màn hình nào)
        if (audioState.isVisible && !showComments) {
            MiniAudioPlayerBar(
                state = audioState,
                onPlayPause = { appViewModel.toggleAudioPlayPause() },
                onCycleSpeed = { appViewModel.cycleAudioSpeed() },
                onCycleTimer = { appViewModel.cycleAudioTimer() },
                onClose = { appViewModel.closeAudioPlayer() },
                onSeek = { frac -> appViewModel.seekAudio(frac) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 10.dp)
                    .padding(bottom = if (!isReading && !isEditingProfile) 92.dp else 60.dp)
            )
        }

        // Ẩn thanh điều hướng khi đang đọc truyện hoặc đang chỉnh sửa thông tin
        if (!isReading && !isEditingProfile) {
            BottomNavBar(
                selectedIndex = selectedTab,
                onSelect = { index ->
                    if (index == 0 && selectedTab == 0) {
                        selectedComicId = null
                        readingChapter = null
                        showComments = false
                        showGroup = false
                        showSearch = false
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
