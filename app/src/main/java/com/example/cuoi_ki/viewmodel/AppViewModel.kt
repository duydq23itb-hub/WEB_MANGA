package com.example.cuoi_ki.viewmodel

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.cuoi_ki.data.local.OfflineChapterDatabase
import com.example.cuoi_ki.data.local.OfflineChapterRecord
import com.example.cuoi_ki.data.model.*
import com.example.cuoi_ki.data.repository.AuthRepository
import com.example.cuoi_ki.data.repository.ComicRepository
import com.example.cuoi_ki.data.repository.RegisterResult
import com.example.cuoi_ki.data.repository.StorageRepository
import com.example.cuoi_ki.service.AudioUiState
import com.example.cuoi_ki.service.StoryAudioPlayer
import com.example.cuoi_ki.ui.detail.Chapter
import com.example.cuoi_ki.ui.home.Comic
import com.example.cuoi_ki.ui.home.RecommendInfo
import com.example.cuoi_ki.ui.home.sampleComics
import com.example.cuoi_ki.ui.home.sampleRecommendInfo
import com.example.cuoi_ki.ui.library.FollowEntry
import com.example.cuoi_ki.ui.library.RecentEntry
import com.example.cuoi_ki.ui.profile.UserProfile
import com.example.cuoi_ki.ui.profile.sampleProfile
import com.example.cuoi_ki.ui.reader.ChapterRepository
import com.example.cuoi_ki.ui.reader.Comment
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AppUiState(
    val isCheckingSession: Boolean = true,
    val isLoggedIn: Boolean = false,
    val authLoading: Boolean = false,
    val authError: String? = null,
    val authInfo: String? = null,
    val profileDto: ProfileDto? = null,
    val userProfile: UserProfile = sampleProfile,
    val profileMessage: String? = null,

    val comicsDto: List<ComicDto> = emptyList(),
    val genresDto: List<GenreDto> = emptyList(),
    val groupsDto: List<TranslatorGroupDto> = emptyList(),
    val chaptersByComicId: Map<Int, List<ChapterDto>> = emptyMap(),
    val progressByComicId: Map<Int, UserComicProgressDto> = emptyMap(),
    val groupFollowById: Map<Int, UserGroupFollowDto> = emptyMap(),
    val likedComicIds: Set<Int> = emptySet(),
    val likedChaptersKey: Set<String> = emptySet(),
    val checkingChapterComicIds: Set<Int> = emptySet(),
    val checkedStorageComicIds: Set<Int> = emptySet(),
    val userRatings: Map<Int, Int> = emptyMap(),
    val viewedComicIdsInSession: Set<Int> = emptySet(),

    // Dữ liệu Tải về đọc & nghe Offline (SQLite cục bộ)
    val downloadedChapters: List<OfflineChapterRecord> = emptyList(),
    val downloadingChapterKeys: Set<String> = emptySet(),

    // Bình luận
    val currentChapterComments: List<CommentDto> = emptyList(),
    val commentReactions: Map<Int, String> = emptyMap(),

    // Lịch sử tìm kiếm gần đây
    val recentSearches: List<String> = emptyList(),

    // Dữ liệu quản trị Admin
    val adminUsers: List<ProfileDto> = emptyList(),
    val adminComments: List<CommentDto> = emptyList(),
    val adminStatusMessage: String? = null
)

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val authRepo = AuthRepository()
    private val comicRepo = ComicRepository()
    private val storageRepo = StorageRepository()
    private val offlineDb = OfflineChapterDatabase(application)
    private val audioPlayer = StoryAudioPlayer(application) { cid, chapNum, posMs ->
        saveAudioProgress(cid, chapNum, posMs)
    }
    private val prefs = application.getSharedPreferences("drawnrealm_prefs", Context.MODE_PRIVATE)

    private val _uiState = MutableStateFlow(AppUiState())
    val uiState: StateFlow<AppUiState> = _uiState.asStateFlow()

    val audioState: StateFlow<AudioUiState> = audioPlayer.state

    init {
        loadRecentSearches()
        loadSavedLikes()
        refreshOfflineDownloads()
        bootstrap()
    }

    private fun bootstrap() {
        viewModelScope.launch {
            loadPublicCatalog()
            val rememberMe = prefs.getBoolean("remember_me", true)
            val restored = if (rememberMe) authRepo.restoreSessionProfile() else null
            if (restored != null) {
                _uiState.update {
                    it.copy(
                        isCheckingSession = false,
                        isLoggedIn = true,
                        profileDto = restored,
                        userProfile = restored.toUserProfile()
                    )
                }
                loadPersonalData(restored.id)
            } else {
                _uiState.update { it.copy(isCheckingSession = false) }
            }
        }
    }

    fun clearAuthMessages() {
        _uiState.update { it.copy(authError = null, authInfo = null) }
    }

    // =========================================================================
    // 1. AUTHENTICATION & PROFILE
    // =========================================================================

    fun login(
        usernameOrEmail: String,
        password: String,
        rememberMe: Boolean,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(authLoading = true, authError = null, authInfo = null) }
            val result = authRepo.login(usernameOrEmail, password)
            result.onSuccess { profile ->
                prefs.edit().putBoolean("remember_me", rememberMe).apply()
                _uiState.update {
                    it.copy(
                        authLoading = false,
                        isLoggedIn = true,
                        profileDto = profile,
                        userProfile = profile.toUserProfile()
                    )
                }
                loadPublicCatalog()
                loadPersonalData(profile.id)
                onSuccess()
            }.onFailure { err ->
                _uiState.update { it.copy(authLoading = false, authError = err.message) }
            }
        }
    }

    fun register(
        username: String,
        email: String,
        password: String,
        onNavigateToLogin: () -> Unit,
        onLoggedInDirectly: () -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(authLoading = true, authError = null, authInfo = null) }
            when (val res = authRepo.register(username, email, password)) {
                is RegisterResult.SuccessLoggedIn -> {
                    _uiState.update {
                        it.copy(
                            authLoading = false,
                            isLoggedIn = true,
                            profileDto = res.profile,
                            userProfile = res.profile.toUserProfile()
                        )
                    }
                    loadPublicCatalog()
                    loadPersonalData(res.profile.id)
                    onLoggedInDirectly()
                }
                is RegisterResult.SuccessVerifyEmail -> {
                    _uiState.update { it.copy(authLoading = false, authInfo = res.message) }
                    onNavigateToLogin()
                }
                is RegisterResult.Error -> {
                    _uiState.update { it.copy(authLoading = false, authError = res.message) }
                }
            }
        }
    }

    fun forgotPassword(usernameOrEmail: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(authLoading = true, authError = null, authInfo = null) }
            authRepo.sendPasswordReset(usernameOrEmail)
                .onSuccess { msg ->
                    _uiState.update { it.copy(authLoading = false, authInfo = msg) }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(authLoading = false, authError = err.message) }
                }
        }
    }

    fun updateProfile(updated: UserProfile, newPassword: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(userProfile = updated, profileMessage = null) }
            authRepo.updateProfile(updated, newPassword)
                .onSuccess { dto ->
                    _uiState.update {
                        it.copy(
                            profileDto = dto,
                            userProfile = dto.toUserProfile(),
                            profileMessage = "Đã lưu thông tin tài khoản lên Supabase!"
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(profileMessage = err.message) }
                }
        }
    }

    fun uploadAvatarFromUri(uri: Uri) {
        val uid = authRepo.currentUserId() ?: "local_user"
        viewModelScope.launch {
            _uiState.update { it.copy(profileMessage = "Đang tải ảnh đại diện lên...") }
            storageRepo.uploadAvatarFromUri(getApplication(), uid, uri)
                .onSuccess { uploadedUrl ->
                    val nextProfile = _uiState.value.userProfile.copy(avatarUrl = uploadedUrl)
                    _uiState.update { it.copy(userProfile = nextProfile) }
                    if (authRepo.currentUserId() != null) {
                        authRepo.updateProfile(nextProfile, "")
                            .onSuccess { dto ->
                                _uiState.update {
                                    it.copy(
                                        profileDto = dto,
                                        userProfile = dto.toUserProfile(),
                                        profileMessage = "Đã cập nhật ảnh đại diện thành công!"
                                    )
                                }
                            }
                    } else {
                        _uiState.update { it.copy(profileMessage = "Đã cập nhật ảnh đại diện!") }
                    }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(profileMessage = "Không đổi được ảnh: ${e.message}") }
                }
        }
    }

    fun uploadAvatarFromBitmap(bitmap: Bitmap) {
        val uid = authRepo.currentUserId() ?: "local_user"
        viewModelScope.launch {
            _uiState.update { it.copy(profileMessage = "Đang xử lý ảnh chụp...") }
            storageRepo.uploadAvatarFromBitmap(getApplication(), uid, bitmap)
                .onSuccess { uploadedUrl ->
                    val nextProfile = _uiState.value.userProfile.copy(avatarUrl = uploadedUrl)
                    _uiState.update { it.copy(userProfile = nextProfile) }
                    if (authRepo.currentUserId() != null) {
                        authRepo.updateProfile(nextProfile, "")
                            .onSuccess { dto ->
                                _uiState.update {
                                    it.copy(
                                        profileDto = dto,
                                        userProfile = dto.toUserProfile(),
                                        profileMessage = "Đã cập nhật ảnh chụp đại diện!"
                                    )
                                }
                            }
                    }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(profileMessage = "Lỗi lưu ảnh chụp: ${e.message}") }
                }
        }
    }

    fun removeAvatar() {
        val nextProfile = _uiState.value.userProfile.copy(avatarUrl = "")
        updateProfile(nextProfile, "")
    }

    fun logout(onDone: () -> Unit) {
        viewModelScope.launch {
            audioPlayer.close()
            authRepo.logout()
            _uiState.update {
                it.copy(
                    isLoggedIn = false,
                    profileDto = null,
                    progressByComicId = emptyMap(),
                    groupFollowById = emptyMap(),
                    commentReactions = emptyMap(),
                    userRatings = emptyMap()
                )
            }
            onDone()
        }
    }

    // =========================================================================
    // 2. CATALOG & USER PROGRESS LOADERS
    // =========================================================================

    fun loadPublicCatalog() {
        viewModelScope.launch {
            val comics = runCatching { comicRepo.getAllComics() }.getOrDefault(emptyList())
            val genres = runCatching { comicRepo.getAllGenres() }.getOrDefault(emptyList())
            val groups = runCatching { comicRepo.getAllGroups() }.getOrDefault(emptyList())
            _uiState.update {
                it.copy(
                    comicsDto = comics,
                    genresDto = genres,
                    groupsDto = groups
                )
            }
        }
    }

    private suspend fun loadPersonalData(userId: String) {
        loadSavedLikes(userId)
        val progress = runCatching { comicRepo.getUserProgressList(userId) }.getOrDefault(emptyList())
        val groupFollows = runCatching { comicRepo.getUserGroupFollows(userId) }.getOrDefault(emptyList())
        val reactions = runCatching { comicRepo.getUserCommentReactions(userId) }.getOrDefault(emptyMap())
        val ratings = runCatching { comicRepo.getUserComicRatings(userId) }.getOrDefault(emptyMap())
        _uiState.update {
            it.copy(
                progressByComicId = progress.associateBy { p -> p.comicId },
                groupFollowById = groupFollows.associateBy { g -> g.groupId },
                commentReactions = reactions,
                userRatings = ratings
            )
        }
    }

    private fun loadSavedLikes(userId: String = authRepo.currentUserId() ?: "guest") {
        val comicIds = prefs.getStringSet("liked_comics_$userId", emptySet())
            ?.mapNotNull { it.toIntOrNull() }
            ?.toSet()
            .orEmpty()
        val chapKeys = prefs.getStringSet("liked_chaps_$userId", emptySet()).orEmpty()
        _uiState.update { it.copy(likedComicIds = comicIds, likedChaptersKey = chapKeys) }
    }

    private fun persistSavedLikes(comicIds: Set<Int>, chapKeys: Set<String>) {
        val userId = authRepo.currentUserId() ?: "guest"
        prefs.edit()
            .putStringSet("liked_comics_$userId", comicIds.map { it.toString() }.toSet())
            .putStringSet("liked_chaps_$userId", chapKeys)
            .apply()
    }

    fun onViewComicDetail(comicId: Int) {
        ensureChaptersLoaded(comicId)
        viewModelScope.launch {
            // Luôn kiểm tra lại số lượt tim (like_count) mới nhất từ CSDL Supabase để hiển thị chính xác
            val latestLikes = comicRepo.fetchComicLikeCountFromDb(comicId)
            if (latestLikes != null) {
                _uiState.update { s ->
                    s.copy(
                        comicsDto = s.comicsDto.map {
                            if (it.id == comicId) it.copy(likeCount = latestLikes) else it
                        }
                    )
                }
            }
        }
        if (comicId in _uiState.value.viewedComicIdsInSession) return
        val dto = comicDtoOf(comicId) ?: return
        _uiState.update { it.copy(viewedComicIdsInSession = it.viewedComicIdsInSession + comicId) }
        viewModelScope.launch {
            val updated = comicRepo.incrementComicView(dto)
            _uiState.update { s ->
                s.copy(comicsDto = s.comicsDto.map { if (it.id == comicId) updated else it })
            }
        }
    }

    fun rateComic(comicId: Int, stars: Int) {
        val cleanStars = stars.coerceIn(1, 5)
        val comic = comicDtoOf(comicId) ?: return
        val prevStars = _uiState.value.userRatings[comicId]
        val optimisticRating = ComicRepository.calculateUpdatedRating(comic.rating, cleanStars, prevStars)

        _uiState.update { s ->
            s.copy(
                userRatings = s.userRatings + (comicId to cleanStars),
                comicsDto = s.comicsDto.map { if (it.id == comicId) it.copy(rating = optimisticRating) else it }
            )
        }

        val uid = authRepo.currentUserId() ?: return
        viewModelScope.launch {
            val serverRating = comicRepo.submitComicRating(uid, comic, cleanStars, prevStars)
            _uiState.update { s ->
                s.copy(
                    comicsDto = s.comicsDto.map { if (it.id == comicId) it.copy(rating = serverRating) else it }
                )
            }
        }
    }

    /**
     * Lấy đường link ảnh/thư mục của truyện trên Supabase Storage để dò tên các thư mục "chap <số>" thực tế,
     * sau đó ghép với metadata (audio/text/lượt tim) từ bảng chapters trong CSDL để hiển thị đúng số chương thật.
     */
    fun ensureChaptersLoaded(comicId: Int, forceRefresh: Boolean = false) {
        if (!forceRefresh && comicId in _uiState.value.checkedStorageComicIds) return
        if (comicId in _uiState.value.checkingChapterComicIds) return

        viewModelScope.launch {
            _uiState.update { it.copy(checkingChapterComicIds = it.checkingChapterComicIds + comicId) }

            val comicDto = comicDtoOf(comicId)
            val fallbackUi = sampleComics.find { it.id == comicId }
            val comicLinkOrFolder = comicDto?.coverUrl?.takeIf { it.isNotBlank() }
                ?: comicDto?.folder?.takeIf { it.isNotBlank() }
                ?: fallbackUi?.coverUrl.orEmpty()

            val storageChapNums = runCatching {
                ChapterRepository.listChapterNumbers(comicLinkOrFolder)
            }.getOrDefault(emptyList())

            val dbChaps = runCatching {
                comicRepo.getChaptersForComic(comicId)
            }.getOrDefault(emptyList())
            val dbByNum = dbChaps.associateBy { it.chapterNumber }

            // Giữ các chương thực tế tồn tại thư mục "chap <số>" trên Storage + các chương Admin tự upload thêm (id > 123 hoặc có file MP3)
            val adminCustomChaps = dbChaps.filter { it.audioUrl.isNotBlank() || it.id > 123 }
            val mergedNumbers = (storageChapNums + adminCustomChaps.map { it.chapterNumber })
                .distinct()
                .sortedDescending()

            val resolvedChapters = mergedNumbers.map { num ->
                dbByNum[num] ?: ChapterDto(
                    comicId = comicId,
                    chapterNumber = num,
                    title = "Chương $num",
                    thumbUrl = comicDto?.coverUrl ?: fallbackUi?.coverUrl.orEmpty(),
                    likeCount = comicDto?.likeCount ?: 0,
                    publishedDate = "Mới cập nhật"
                )
            }

            val detectedMax = resolvedChapters.maxOfOrNull { it.chapterNumber } ?: 0
            if (detectedMax > 0) {
                comicRepo.syncDetectedChapterCountToDb(comicId, detectedMax)
            }

            _uiState.update { s ->
                s.copy(
                    chaptersByComicId = s.chaptersByComicId + (comicId to resolvedChapters),
                    checkingChapterComicIds = s.checkingChapterComicIds - comicId,
                    checkedStorageComicIds = s.checkedStorageComicIds + comicId,
                    comicsDto = if (detectedMax > 0) {
                        s.comicsDto.map { c ->
                            if (c.id == comicId) c.copy(totalChapters = detectedMax) else c
                        }
                    } else s.comicsDto
                )
            }
        }
    }

    // =========================================================================
    // 3. UI DATA ACCESSORS (Tương thích 100% với UI của Partner, có fallback an toàn)
    // =========================================================================

    fun allUiComics(): List<Comic> {
        val dtos = _uiState.value.comicsDto
        return if (dtos.isNotEmpty()) dtos.map { it.toUiComic() } else sampleComics
    }

    fun heroUiComics(): List<Comic> {
        val dtos = _uiState.value.comicsDto
        if (dtos.isEmpty()) return sampleComics.take(5)
        val heroes = dtos.filter { it.isHeroBanner }
        return (if (heroes.isNotEmpty()) heroes else dtos.take(5)).map { it.toUiComic() }
    }

    fun trendingUiComics(): List<Comic> {
        val dtos = _uiState.value.comicsDto
        if (dtos.isEmpty()) return sampleComics
        return dtos.sortedByDescending { it.viewCount }.map { it.toUiComic() }
    }

    fun favoriteRankedUiComics(): List<Comic> {
        val dtos = _uiState.value.comicsDto
        if (dtos.isEmpty()) return sampleComics.drop(1) + sampleComics.take(1)
        return dtos.sortedByDescending { it.likeCount }.map { it.toUiComic() }
    }

    fun recommendedUiComics(): List<Comic> {
        val dtos = _uiState.value.comicsDto
        if (dtos.isEmpty()) return sampleComics
        val recs = dtos.filter { it.isRecommended }
        return (if (recs.isNotEmpty()) recs else dtos).map { it.toUiComic() }
    }

    fun recommendInfoOf(comic: Comic): RecommendInfo {
        val dto = _uiState.value.comicsDto.find { it.id == comic.id }
        return dto?.toRecommendInfo() ?: sampleRecommendInfo(comic)
    }

    fun comicDtoOf(comicId: Int): ComicDto? =
        _uiState.value.comicsDto.find { it.id == comicId }

    fun totalChaptersOf(comicId: Int): Int {
        val checked = comicId in _uiState.value.checkedStorageComicIdSet()
        val loadedList = _uiState.value.chaptersByComicId[comicId]
        if (checked && loadedList != null) {
            return loadedList.maxOfOrNull { it.chapterNumber } ?: 0
        }
        val loaded = loadedList?.maxOfOrNull { it.chapterNumber }
        val fromComic = comicDtoOf(comicId)?.totalChapters
        return loaded ?: fromComic ?: 1
    }

    private fun AppUiState.checkedStorageComicIdSet(): Set<Int> = checkedStorageComicIds

    fun uiChaptersFor(comic: Comic): List<Chapter> {
        val progress = _uiState.value.progressByComicId[comic.id]
        val readSet = progress?.readChapters?.toSet() ?: emptySet()
        val bookmarkedSet = progress?.bookmarkedChapters?.toSet() ?: emptySet()
        val dtos = _uiState.value.chaptersByComicId[comic.id]

        if (dtos != null) {
            if (dtos.isEmpty()) return emptyList()
            val maxChap = dtos.maxOf { it.chapterNumber }
            return dtos.sortedByDescending { it.chapterNumber }.map {
                it.toUiChapter(comic.coverUrl, readSet, bookmarkedSet, maxChap)
            }
        }

        // Trong lúc đang dò các thư mục chap thực tế trên Storage, trả về danh sách rỗng để hiển thị vòng xoay tải thay vì số chương giả
        return emptyList()
    }

    fun genreChipsFor(comicId: Int): List<Pair<String, Color>> {
        val genreColorMap = _uiState.value.genresDto.associate { it.name to it.toComposeColor() }
        val comicGenres = comicDtoOf(comicId)?.genres.orEmpty()
        if (comicGenres.isNotEmpty()) {
            return comicGenres.map { name -> name to (genreColorMap[name] ?: Color(0xFF2D9CFF)) }
        }
        return _uiState.value.genresDto.map { it.name to it.toComposeColor() }.ifEmpty {
            listOf(
                "Phiêu lưu" to Color(0xFF26CA41),
                "Hành động" to Color(0xFFFF3B30),
                "Manhwa" to Color(0xFFE0DC2C),
                "Fantasy" to Color(0xFF9B4DFF),
                "Siêu nhiên" to Color(0xFF2D9CFF)
            )
        }
    }

    fun similarSectionsFor(comicId: Int): List<Pair<String, List<Comic>>> {
        val current = comicDtoOf(comicId)
        val others = _uiState.value.comicsDto.filter { it.id != comicId }
        if (current == null || others.isEmpty()) {
            val fallback = allUiComics().filter { it.id != comicId }
            return listOf("Siêu nhiên" to fallback, "Fantasy" to fallback.reversed())
        }
        val sections = current.genres.take(3).mapNotNull { g ->
            val matched = others.filter { g in it.genres }.map { it.toUiComic() }
            if (matched.isNotEmpty()) g to matched else null
        }
        return sections.ifEmpty {
            listOf("Cùng chuyên mục" to others.map { it.toUiComic() })
        }
    }

    fun latestChapterLabel(comic: Comic): String {
        val loaded = _uiState.value.chaptersByComicId[comic.id]
        if (loaded != null) {
            val maxChap = loaded.maxOfOrNull { it.chapterNumber }
            return if (maxChap != null) "Chương $maxChap" else "Đang cập nhật"
        }
        val total = comicDtoOf(comic.id)?.totalChapters ?: 1
        return "Chương $total"
    }

    fun continueChapterFor(comicId: Int): Int {
        val p = _uiState.value.progressByComicId[comicId]
        val available = _uiState.value.chaptersByComicId[comicId]?.map { it.chapterNumber }.orEmpty()
        val preferred = p?.bookmarkedChapters?.maxOrNull() ?: p?.lastChapterNumber ?: 1
        return if (available.isNotEmpty()) {
            if (preferred in available) preferred else available.minOrNull() ?: 1
        } else {
            preferred
        }
    }

    // =========================================================================
    // 4. SỰ KIỆN ĐỌC TRUYỆN, BOOKMARK, YÊU THÍCH, NHÓM DỊCH
    // =========================================================================

    fun onOpenChapter(comicId: Int, chapterNumber: Int) {
        loadComments(comicId, chapterNumber)
        val uid = authRepo.currentUserId() ?: return
        val existing = _uiState.value.progressByComicId[comicId]
        viewModelScope.launch {
            runCatching {
                comicRepo.markChapterRead(uid, comicId, chapterNumber, existing)
            }.onSuccess { updated ->
                _uiState.update {
                    it.copy(progressByComicId = it.progressByComicId + (comicId to updated))
                }
            }
        }
    }

    fun onChapterPagesDiscovered(comicId: Int, chapterNumber: Int, urls: List<String>) {
        if (urls.isEmpty()) return
        viewModelScope.launch {
            comicRepo.cacheChapterPageUrls(comicId, chapterNumber, urls)
        }
    }

    fun toggleChapterBookmark(comicId: Int, chapterNumber: Int) {
        val uid = authRepo.currentUserId() ?: return
        val existing = _uiState.value.progressByComicId[comicId]
        viewModelScope.launch {
            runCatching {
                comicRepo.toggleChapterBookmark(uid, comicId, chapterNumber, existing)
            }.onSuccess { updated ->
                _uiState.update {
                    it.copy(progressByComicId = it.progressByComicId + (comicId to updated))
                }
            }
        }
    }

    fun toggleComicFavorite(comicId: Int) {
        val uid = authRepo.currentUserId() ?: return
        val existing = _uiState.value.progressByComicId[comicId]
        viewModelScope.launch {
            runCatching {
                comicRepo.toggleComicFavoriteAndFollow(uid, comicId, existing)
            }.onSuccess { updated ->
                _uiState.update {
                    it.copy(progressByComicId = it.progressByComicId + (comicId to updated))
                }
            }
        }
    }

    fun toggleComicNotify(comicId: Int) {
        val uid = authRepo.currentUserId() ?: return
        val existing = _uiState.value.progressByComicId[comicId] ?: return
        viewModelScope.launch {
            runCatching {
                comicRepo.toggleComicNotify(uid, comicId, existing)
            }.onSuccess { updated ->
                _uiState.update {
                    it.copy(progressByComicId = it.progressByComicId + (comicId to updated))
                }
            }
        }
    }

    fun toggleLikeComic(comicId: Int) {
        val currentlyLiked = comicId in _uiState.value.likedComicIds
        val delta = if (currentlyLiked) -1 else 1
        val comic = comicDtoOf(comicId) ?: return

        val nextLikedSet = if (currentlyLiked) {
            _uiState.value.likedComicIds - comicId
        } else {
            _uiState.value.likedComicIds + comicId
        }
        persistSavedLikes(nextLikedSet, _uiState.value.likedChaptersKey)

        _uiState.update { state ->
            state.copy(
                likedComicIds = nextLikedSet,
                comicsDto = state.comicsDto.map {
                    if (it.id == comicId) it.copy(likeCount = (it.likeCount + delta).coerceAtLeast(0)) else it
                }
            )
        }

        viewModelScope.launch {
            val dbVerifiedLikes = comicRepo.toggleComicLikeInDb(comic, delta)
            _uiState.update { state ->
                state.copy(
                    comicsDto = state.comicsDto.map {
                        if (it.id == comicId) it.copy(likeCount = dbVerifiedLikes) else it
                    }
                )
            }
        }
    }

    fun toggleLikeCurrentChapter(comicId: Int, chapterNumber: Int) {
        val key = "${comicId}_$chapterNumber"
        val currentlyLiked = key in _uiState.value.likedChaptersKey
        val delta = if (currentlyLiked) -1 else 1

        val comic = comicDtoOf(comicId)
        val chaps = _uiState.value.chaptersByComicId[comicId].orEmpty()
        val chapter = chaps.find { it.chapterNumber == chapterNumber }

        val nextKeys = if (currentlyLiked) {
            _uiState.value.likedChaptersKey - key
        } else {
            _uiState.value.likedChaptersKey + key
        }
        persistSavedLikes(_uiState.value.likedComicIds, nextKeys)

        _uiState.update { state ->
            val nextComics = state.comicsDto.map {
                if (it.id == comicId) it.copy(likeCount = (it.likeCount + delta).coerceAtLeast(0)) else it
            }
            val nextChaps = if (chapter != null) {
                state.chaptersByComicId + (comicId to chaps.map {
                    if (it.chapterNumber == chapterNumber) {
                        it.copy(likeCount = (it.likeCount + delta).coerceAtLeast(0))
                    } else it
                })
            } else state.chaptersByComicId

            state.copy(
                likedChaptersKey = nextKeys,
                comicsDto = nextComics,
                chaptersByComicId = nextChaps
            )
        }

        if (comic != null) {
            viewModelScope.launch {
                val (verifiedComicLikes, verifiedChapLikes) =
                    comicRepo.toggleChapterLike(comic, chapter, chapterNumber, delta)
                _uiState.update { state ->
                    val latestChaps = state.chaptersByComicId[comicId].orEmpty()
                    state.copy(
                        comicsDto = state.comicsDto.map {
                            if (it.id == comicId) it.copy(likeCount = verifiedComicLikes) else it
                        },
                        chaptersByComicId = state.chaptersByComicId + (comicId to latestChaps.map {
                            if (it.chapterNumber == chapterNumber) it.copy(likeCount = verifiedChapLikes) else it
                        })
                    )
                }
            }
        }
    }

    fun groupForComic(comicId: Int): TranslatorGroupDto {
        val comic = comicDtoOf(comicId)
        val matched = _uiState.value.groupsDto.find {
            it.id == comic?.groupId || it.name.equals(comic?.groupName, ignoreCase = true)
        } ?: _uiState.value.groupsDto.firstOrNull()

        return matched ?: TranslatorGroupDto(
            id = 1,
            name = comic?.groupName ?: "JJay Team",
            specialty = "Chuyên dịch manhwa",
            description = "Fanpage chính thức trên DrawnRealm. Cảm ơn các bạn đã ủng hộ nhóm dịch!",
            followerCount = 425,
            likeCount = 1500
        )
    }

    fun toggleFollowGroup(group: TranslatorGroupDto) {
        val uid = authRepo.currentUserId() ?: return
        val existing = _uiState.value.groupFollowById[group.id]
        viewModelScope.launch {
            runCatching {
                comicRepo.toggleFollowGroup(uid, group, existing)
            }.onSuccess { (followDto, updatedGroup) ->
                _uiState.update { state ->
                    state.copy(
                        groupFollowById = state.groupFollowById + (group.id to followDto),
                        groupsDto = state.groupsDto.map { if (it.id == group.id) updatedGroup else it }
                    )
                }
            }
        }
    }

    fun toggleLikeGroup(group: TranslatorGroupDto) {
        val uid = authRepo.currentUserId() ?: return
        val existing = _uiState.value.groupFollowById[group.id]
        viewModelScope.launch {
            runCatching {
                comicRepo.toggleLikeGroup(uid, group, existing)
            }.onSuccess { (followDto, updatedGroup) ->
                _uiState.update { state ->
                    state.copy(
                        groupFollowById = state.groupFollowById + (group.id to followDto),
                        groupsDto = state.groupsDto.map { if (it.id == group.id) updatedGroup else it }
                    )
                }
            }
        }
    }

    // =========================================================================
    // 5. DỮ LIỆU THƯ VIỆN 3 TABS (GẦN ĐÂY, THEO DÕI, YÊU THÍCH)
    // =========================================================================

    fun buildRecentEntries(): List<RecentEntry> {
        val comicsMap = allUiComics().associateBy { it.id }
        val dtoMap = _uiState.value.comicsDto.associateBy { it.id }
        return _uiState.value.progressByComicId.values
            .filter { it.readChapters.isNotEmpty() }
            .mapNotNull { p ->
                val uiComic = comicsMap[p.comicId] ?: return@mapNotNull null
                val dto = dtoMap[p.comicId]
                val statusText = when {
                    dto?.status == "COMPLETED" -> "Đã có bản full"
                    dto != null && dto.totalChapters > p.lastChapterNumber ->
                        "Đã cập nhật ${dto.totalChapters - p.lastChapterNumber} chap mới"
                    else -> "Đã đọc tới chap mới nhất"
                }
                RecentEntry(
                    comic = uiComic,
                    statusText = statusText,
                    readAgoText = comicRepo.formatRelativeTime(p.lastReadAt, "Đã đọc"),
                    chapterNumber = p.lastChapterNumber
                )
            }
    }

    fun buildFavoriteEntries(): List<RecentEntry> {
        val comicsMap = allUiComics().associateBy { it.id }
        val dtoMap = _uiState.value.comicsDto.associateBy { it.id }
        return _uiState.value.progressByComicId.values
            .filter { it.isFavorite }
            .mapNotNull { p ->
                val uiComic = comicsMap[p.comicId] ?: return@mapNotNull null
                val dto = dtoMap[p.comicId]
                val statusText = when {
                    dto?.status == "COMPLETED" -> "Đã có bản full"
                    dto != null && dto.totalChapters > p.lastChapterNumber ->
                        "Đã cập nhật ${dto.totalChapters - p.lastChapterNumber} chap mới"
                    else -> "Đã lưu vào yêu thích"
                }
                RecentEntry(
                    comic = uiComic,
                    statusText = statusText,
                    readAgoText = comicRepo.formatRelativeTime(p.lastReadAt, "Đã lưu"),
                    chapterNumber = p.lastChapterNumber.coerceAtLeast(1)
                )
            }
    }

    fun buildFollowEntries(): List<FollowEntry> {
        val comicsMap = allUiComics().associateBy { it.id }
        val dtoMap = _uiState.value.comicsDto.associateBy { it.id }
        return _uiState.value.progressByComicId.values
            .filter { it.isFollowing || it.isFavorite }
            .mapNotNull { p ->
                val uiComic = comicsMap[p.comicId] ?: return@mapNotNull null
                val dto = dtoMap[p.comicId]
                val hasNew = dto != null && dto.totalChapters > p.lastChapterNumber
                FollowEntry(
                    comic = uiComic,
                    updateText = if (hasNew) {
                        "Mới cập nhật Chương ${dto?.totalChapters}"
                    } else {
                        comicRepo.formatRelativeTime(dto?.updatedAt, "Đã cập nhật")
                    },
                    hasNewUpdate = hasNew,
                    notifyOn = p.notifyOn
                )
            }
    }

    fun buildFollowedGroups(): List<TranslatorGroupDto> {
        val followedIds = _uiState.value.groupFollowById.values
            .filter { it.isFollowing }
            .map { it.groupId }
            .toSet()
        return _uiState.value.groupsDto.filter { it.id in followedIds }
    }

    // =========================================================================
    // 5B. TẢI VỀ ĐỌC & NGHE OFFLINE (SQLITE CỤC BỘ - TAB "TẢI VỀ")
    // =========================================================================

    fun refreshOfflineDownloads() {
        viewModelScope.launch {
            val list = runCatching { offlineDb.getAllDownloaded() }.getOrDefault(emptyList())
            _uiState.update { it.copy(downloadedChapters = list) }
        }
    }

    fun downloadedChapterNumbersFor(comicId: Int): Set<Int> =
        _uiState.value.downloadedChapters
            .filter { it.comicId == comicId }
            .map { it.chapterNumber }
            .toSet()

    fun downloadingChapterNumbersFor(comicId: Int): Set<Int> =
        _uiState.value.downloadingChapterKeys.mapNotNull { key ->
            val parts = key.split("_")
            if (parts.size == 2 && parts[0].toIntOrNull() == comicId) parts[1].toIntOrNull() else null
        }.toSet()

    fun offlineRecordFor(comicId: Int, chapterNumber: Int): OfflineChapterRecord? =
        _uiState.value.downloadedChapters.find {
            it.comicId == comicId && it.chapterNumber == chapterNumber
        }

    fun toggleDownloadChapter(comic: Comic, chapterNumber: Int) {
        val key = "${comic.id}_$chapterNumber"
        if (key in _uiState.value.downloadingChapterKeys) return

        val existing = offlineRecordFor(comic.id, chapterNumber)
        if (existing != null) {
            removeOfflineChapter(existing)
            return
        }

        val chapDto = _uiState.value.chaptersByComicId[comic.id]
            ?.find { it.chapterNumber == chapterNumber }
        val fallbackDesc = comicDtoOf(comic.id)?.description.orEmpty()
        val text = chapDto?.textContent?.ifBlank { fallbackDesc }.orEmpty()

        viewModelScope.launch {
            _uiState.update { it.copy(downloadingChapterKeys = it.downloadingChapterKeys + key) }
            offlineDb.downloadChapter(
                comic = comic,
                chapterNumber = chapterNumber,
                knownPageUrls = chapDto?.pageUrls.orEmpty(),
                textContent = text,
                audioUrl = chapDto?.audioUrl.orEmpty()
            )
            val updatedList = runCatching { offlineDb.getAllDownloaded() }.getOrDefault(emptyList())
            _uiState.update {
                it.copy(
                    downloadedChapters = updatedList,
                    downloadingChapterKeys = it.downloadingChapterKeys - key
                )
            }
        }
    }

    fun removeOfflineChapter(record: OfflineChapterRecord) {
        viewModelScope.launch {
            runCatching { offlineDb.removeDownloadedChapter(record.comicId, record.chapterNumber) }
            val updatedList = runCatching { offlineDb.getAllDownloaded() }.getOrDefault(emptyList())
            _uiState.update { it.copy(downloadedChapters = updatedList) }
        }
    }

    fun listenOfflineRecord(record: OfflineChapterRecord) {
        val progress = _uiState.value.progressByComicId[record.comicId]
        val resumeMs = if (progress?.lastChapterNumber == record.chapterNumber) progress.lastAudioPosMs else 0L
        audioPlayer.startChapter(
            comicId = record.comicId,
            comicTitle = record.comicTitle,
            chapterNumber = record.chapterNumber,
            audioUrl = record.localAudioUri,
            textContent = record.textContent,
            resumePositionMs = resumeMs
        )
    }

    // =========================================================================
    // 6. BÌNH LUẬN 2 CẤP & LIKE / DISLIKE
    // =========================================================================

    fun loadComments(comicId: Int, chapterNumber: Int) {
        viewModelScope.launch {
            val list = runCatching {
                comicRepo.getCommentsForChapter(comicId, chapterNumber)
            }.getOrDefault(emptyList())
            _uiState.update { it.copy(currentChapterComments = list) }
        }
    }

    fun rootUiComments(): List<Comment> {
        val reactions = _uiState.value.commentReactions
        return _uiState.value.currentChapterComments
            .filter { it.parentId == null }
            .map { it.toUiComment(reactions[it.id]) }
    }

    fun repliesForComment(parentCommentId: Int): List<Comment> {
        val reactions = _uiState.value.commentReactions
        return _uiState.value.currentChapterComments
            .filter { it.parentId == parentCommentId }
            .sortedBy { it.id }
            .map { it.toUiComment(reactions[it.id]) }
    }

    fun sendComment(comicId: Int, chapterNumber: Int, content: String, parentCommentId: Int? = null) {
        val uid = authRepo.currentUserId() ?: return
        val userName = _uiState.value.userProfile.userName.ifBlank { "Bạn đọc" }
        val parentDto = parentCommentId?.let { pid ->
            _uiState.value.currentChapterComments.find { it.id == pid }
        }
        viewModelScope.launch {
            runCatching {
                comicRepo.postComment(comicId, chapterNumber, uid, userName, content, parentDto)
            }.onSuccess { inserted ->
                _uiState.update { state ->
                    val updatedList = listOf(inserted) + state.currentChapterComments.map {
                        if (it.id == parentCommentId) it.copy(replyCount = it.replyCount + 1) else it
                    }
                    state.copy(currentChapterComments = updatedList)
                }
            }
        }
    }

    fun reactComment(commentId: Int, targetReaction: String) {
        val uid = authRepo.currentUserId() ?: return
        val dto = _uiState.value.currentChapterComments.find { it.id == commentId } ?: return
        val current = _uiState.value.commentReactions[commentId]

        viewModelScope.launch {
            runCatching {
                comicRepo.reactToComment(uid, dto, current, targetReaction)
            }.onSuccess { (updatedDto, nextReaction) ->
                _uiState.update { state ->
                    val nextMap = state.commentReactions.toMutableMap()
                    if (nextReaction == null) nextMap.remove(commentId) else nextMap[commentId] = nextReaction
                    state.copy(
                        currentChapterComments = state.currentChapterComments.map {
                            if (it.id == commentId) updatedDto else it
                        },
                        commentReactions = nextMap
                    )
                }
            }
        }
    }

    // =========================================================================
    // 7. TÌM KIẾM & LỊCH SỬ TÌM KIẾM
    // =========================================================================

    private fun loadRecentSearches() {
        val saved = prefs.getString("recent_searches", "")
            ?.split("|")
            ?.filter { it.isNotBlank() }
            .orEmpty()
        _uiState.update { it.copy(recentSearches = saved) }
    }

    fun addRecentSearch(query: String) {
        val clean = query.trim()
        if (clean.isBlank()) return
        val updated = (listOf(clean) + _uiState.value.recentSearches.filterNot {
            it.equals(clean, ignoreCase = true)
        }).take(6)
        prefs.edit().putString("recent_searches", updated.joinToString("|")).apply()
        _uiState.update { it.copy(recentSearches = updated) }
    }

    fun searchComics(
        query: String,
        selectedGenre: String?,
        readingStatusFilter: String? // "READING" | "READ" | null
    ): List<Comic> {
        val dtos = _uiState.value.comicsDto
        val progress = _uiState.value.progressByComicId
        if (dtos.isEmpty()) {
            return sampleComics.filter {
                query.isBlank() || it.title.contains(query.trim(), ignoreCase = true)
            }
        }

        return dtos.filter { comic ->
            val matchQuery = query.isBlank() ||
                comic.title.contains(query.trim(), ignoreCase = true) ||
                comic.author.contains(query.trim(), ignoreCase = true)

            val matchGenre = selectedGenre == null || comic.genres.any {
                it.equals(selectedGenre, ignoreCase = true)
            }

            val p = progress[comic.id]
            val matchStatus = when (readingStatusFilter) {
                "READING" -> p != null && p.readChapters.isNotEmpty() && p.lastChapterNumber < comic.totalChapters
                "READ" -> p != null && p.lastChapterNumber >= comic.totalChapters
                else -> true
            }

            matchQuery && matchGenre && matchStatus
        }.map { it.toUiComic() }
    }

    // =========================================================================
    // 8. NGHE TRUYỆN (DUAL-MODE EXOPLAYER + FOREGROUND SERVICE + TTS TIẾNG VIỆT)
    // =========================================================================

    fun startListening(comic: Comic, chapterNumber: Int) {
        ensureChaptersLoaded(comic.id)
        val offlineRec = offlineRecordFor(comic.id, chapterNumber)
        val chapDto = _uiState.value.chaptersByComicId[comic.id]
            ?.find { it.chapterNumber == chapterNumber }
        val comicDesc = comicDtoOf(comic.id)?.description.orEmpty()

        val resolvedAudioUrl = offlineRec?.localAudioUri?.takeIf { it.isNotBlank() }
            ?: chapDto?.audioUrl.orEmpty()

        val text = offlineRec?.textContent?.takeIf { it.isNotBlank() }
            ?: chapDto?.textContent?.takeIf { it.isNotBlank() }
            ?: ("Bạn đang nghe bộ truyện ${comic.title}, chương $chapterNumber. $comicDesc")

        val progress = _uiState.value.progressByComicId[comic.id]
        val resumeMs = if (progress?.lastChapterNumber == chapterNumber) progress.lastAudioPosMs else 0L

        audioPlayer.startChapter(
            comicId = comic.id,
            comicTitle = comic.title,
            chapterNumber = chapterNumber,
            audioUrl = resolvedAudioUrl,
            textContent = text,
            resumePositionMs = resumeMs
        )
        onOpenChapter(comic.id, chapterNumber)
    }

    private fun saveAudioProgress(comicId: Int, chapterNumber: Int, positionMs: Long) {
        if (comicId <= 0) return
        val uid = authRepo.currentUserId() ?: return
        val existing = _uiState.value.progressByComicId[comicId]
        viewModelScope.launch {
            val updated = comicRepo.saveAudioPosition(uid, comicId, chapterNumber, positionMs, existing)
            _uiState.update {
                it.copy(progressByComicId = it.progressByComicId + (comicId to updated))
            }
        }
    }

    fun toggleAudioPlayPause() = audioPlayer.togglePlayPause()
    fun seekAudio(fraction: Float) = audioPlayer.seekToFraction(fraction)
    fun cycleAudioSpeed() = audioPlayer.cycleSpeed()
    fun cycleAudioTimer() = audioPlayer.cycleSleepTimer()
    fun closeAudioPlayer() = audioPlayer.close()

    // =========================================================================
    // 9. QUẢN TRỊ ADMIN (FULL CRUD USERS, COMICS, CHAPTERS & AUDIO, COMMENTS)
    // =========================================================================

    fun loadAdminDashboard() {
        viewModelScope.launch {
            val users = runCatching { comicRepo.adminGetAllProfiles() }.getOrDefault(emptyList())
            val comments = runCatching { comicRepo.adminGetAllComments() }.getOrDefault(emptyList())
            loadPublicCatalog()
            _uiState.update { it.copy(adminUsers = users, adminComments = comments, adminStatusMessage = null) }
        }
    }

    fun adminToggleRole(profile: ProfileDto) {
        viewModelScope.launch {
            runCatching { comicRepo.adminToggleUserRole(profile) }
                .onSuccess { updated ->
                    _uiState.update { s ->
                        s.copy(
                            adminUsers = s.adminUsers.map { if (it.id == updated.id) updated else it },
                            adminStatusMessage = "Đã đổi quyền của ${updated.username} thành ${updated.role}"
                        )
                    }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(adminStatusMessage = "Lỗi phân quyền: ${e.message}") }
                }
        }
    }

    fun adminDeleteUser(profileId: String) {
        if (profileId == authRepo.currentUserId()) return
        viewModelScope.launch {
            runCatching { comicRepo.adminDeleteProfile(profileId) }
                .onSuccess {
                    _uiState.update { s ->
                        s.copy(
                            adminUsers = s.adminUsers.filterNot { it.id == profileId },
                            adminStatusMessage = "Đã xóa hồ sơ người dùng."
                        )
                    }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(adminStatusMessage = "Không xóa được người dùng: ${e.message}") }
                }
        }
    }

    fun adminCreateComic(title: String, author: String, folder: String, description: String) {
        adminCreateComicWithCover(title, author, folder, description, null)
    }

    fun adminCreateComicWithCover(
        title: String,
        author: String,
        folder: String,
        description: String,
        coverUri: Uri?
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val cleanFolder = folder.trim().ifBlank { title.trim() }
            val uploadedCover = if (coverUri != null) {
                storageRepo.uploadComicCoverFromUri(getApplication(), cleanFolder, coverUri).getOrDefault("")
            } else ""

            val dto = ComicInsertDto(
                title = title.trim(),
                author = author.trim().ifBlank { "Tác giả mới" },
                folder = cleanFolder,
                coverUrl = uploadedCover,
                bannerUrl = uploadedCover,
                description = description.trim()
            )
            runCatching { comicRepo.adminCreateComic(dto) }
                .onSuccess {
                    loadPublicCatalog()
                    _uiState.update { it.copy(adminStatusMessage = "Đã thêm truyện mới: ${dto.title}") }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(adminStatusMessage = "Không thêm được truyện (cần quyền ADMIN): ${e.message}") }
                }
        }
    }

    fun adminUpdateComicFull(
        comicId: Int,
        title: String,
        author: String,
        description: String,
        status: String,
        isHeroBanner: Boolean,
        coverUri: Uri?
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val uploadedCover = if (coverUri != null) {
                storageRepo.uploadComicCoverFromUri(getApplication(), title, coverUri).getOrDefault("")
            } else ""

            runCatching {
                comicRepo.adminUpdateComicFull(
                    comicId = comicId,
                    title = title,
                    author = author,
                    description = description,
                    status = status,
                    isHeroBanner = isHeroBanner,
                    coverUrl = uploadedCover
                )
            }.onSuccess {
                loadPublicCatalog()
                _uiState.update { it.copy(adminStatusMessage = "Đã cập nhật truyện #$comicId: $title") }
            }.onFailure { e ->
                _uiState.update { it.copy(adminStatusMessage = "Lỗi cập nhật truyện: ${e.message}") }
            }
        }
    }

    fun adminDeleteComic(comicId: Int) {
        viewModelScope.launch {
            runCatching { comicRepo.adminDeleteComic(comicId) }
                .onSuccess {
                    loadPublicCatalog()
                    _uiState.update { it.copy(adminStatusMessage = "Đã xóa truyện #$comicId") }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(adminStatusMessage = "Không xóa được truyện: ${e.message}") }
                }
        }
    }

    fun adminAddChapter(comicId: Int, chapterNumber: Int, textContent: String, audioUrl: String) {
        adminSaveChapterWithAudio(comicId, chapterNumber, textContent, audioUrl, null, isEdit = false)
    }

    fun adminSaveChapterWithAudio(
        comicId: Int,
        chapterNumber: Int,
        textContent: String,
        audioUrl: String,
        audioUri: Uri?,
        isEdit: Boolean
    ) {
        viewModelScope.launch {
            val uploadedAudio = if (audioUri != null) {
                _uiState.update { it.copy(adminStatusMessage = "Đang tải file Audio lên...") }
                storageRepo.uploadChapterAudioFromUri(getApplication(), comicId, chapterNumber, audioUri)
                    .getOrDefault("")
            } else ""

            val finalAudio = uploadedAudio.ifBlank { audioUrl.trim() }
            val cover = comicDtoOf(comicId)?.coverUrl.orEmpty()

            val result = runCatching {
                if (isEdit) {
                    comicRepo.adminUpdateChapter(comicId, chapterNumber, textContent, finalAudio)
                } else {
                    comicRepo.adminAddChapter(
                        ChapterInsertDto(
                            comicId = comicId,
                            chapterNumber = chapterNumber,
                            title = "Chương $chapterNumber",
                            thumbUrl = cover,
                            textContent = textContent.trim(),
                            audioUrl = finalAudio
                        )
                    )
                }
            }

            result.onSuccess {
                _uiState.update { s ->
                    s.copy(
                        checkedStorageComicIds = s.checkedStorageComicIds - comicId,
                        adminStatusMessage = if (isEdit) {
                            "Đã cập nhật Chương $chapterNumber!"
                        } else {
                            "Đã thêm Chương $chapterNumber (kèm nội dung Nghe truyện)!"
                        }
                    )
                }
                ensureChaptersLoaded(comicId, forceRefresh = true)
                loadPublicCatalog()
            }.onFailure { e ->
                _uiState.update { it.copy(adminStatusMessage = "Lỗi lưu chương: ${e.message}") }
            }
        }
    }

    fun adminDeleteChapter(comicId: Int, chapterNumber: Int) {
        viewModelScope.launch {
            runCatching { comicRepo.adminDeleteChapter(comicId, chapterNumber) }
                .onSuccess {
                    _uiState.update { s ->
                        s.copy(
                            checkedStorageComicIds = s.checkedStorageComicIds - comicId,
                            adminStatusMessage = "Đã xóa Chương $chapterNumber của truyện #$comicId"
                        )
                    }
                    ensureChaptersLoaded(comicId, forceRefresh = true)
                    loadPublicCatalog()
                }
                .onFailure { e ->
                    _uiState.update { it.copy(adminStatusMessage = "Không xóa được chương: ${e.message}") }
                }
        }
    }

    fun adminDeleteComment(commentId: Int) {
        viewModelScope.launch {
            runCatching { comicRepo.adminDeleteComment(commentId) }
                .onSuccess {
                    _uiState.update { s ->
                        s.copy(
                            adminComments = s.adminComments.filterNot { it.id == commentId },
                            adminStatusMessage = "Đã xóa bình luận #$commentId"
                        )
                    }
                }
        }
    }

    override fun onCleared() {
        super.onCleared()
        audioPlayer.release()
    }
}
