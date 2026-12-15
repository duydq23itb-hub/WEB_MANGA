package com.example.cuoi_ki.ui.profile

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.example.cuoi_ki.ui.components.AssetLinks
import com.example.cuoi_ki.ui.components.RemoteIcon
import com.example.cuoi_ki.ui.theme.YellowButton
import com.example.cuoi_ki.ui.theme.YellowButtonText

// ---------------- Model (sau này backend trả về đúng dạng này) ----------------

data class UserProfile(
    val userName: String,
    val phone: String,
    val email: String,
    val bio: String,             // tiểu sử: chữ nhỏ dưới tên
    val about: String,           // phần "Giới thiệu"
    val avatarUrl: String = ""   // rỗng -> hiện chữ cái đầu của tên
)

/** Cho phép lưu UserProfile qua rememberSaveable (xoay màn hình không mất dữ liệu). */
val UserProfileSaver = listSaver<UserProfile, String>(
    save = { listOf(it.userName, it.phone, it.email, it.bio, it.about, it.avatarUrl) },
    restore = { UserProfile(it[0], it[1], it[2], it[3], it[4], it[5]) }
)

// ---------------- Dữ liệu mẫu (sau này thay bằng dữ liệu từ Supabase) ----------------

val sampleProfile = UserProfile(
    userName = "Duy Dinh Quoc",
    phone = "093273948",
    email = "duydq23.itb@vku.udn.vn",
    bio = "Mê truyện tranh, thích fantasy và hành động.",
    about = "Mình đọc truyện mỗi tối trước khi đi ngủ. Đang theo dõi khá nhiều bộ manhwa và " +
            "luôn tìm kiếm những tác phẩm mới hay để thêm vào thư viện."
)

// ---------------- Link icon (dùng lại icon của màn đăng nhập) ----------------

private val ICON_EYE = AssetLinks.asset("ic_eye.png")
private val ICON_EYE_OFF = AssetLinks.asset("ic_eye_off.png")

// ---------------- Màu / kích thước ----------------

private val ScreenDark = Color(0xFF111827)
private val ScreenBlue = Color(0xFF3D578D)
private val Navy = Color(0xFF0A112C)
private val CoverColor = Color(0xFFE6E3DC)      // khối màu trơn (trắng ngà) phía trên
private val SubText = Color(0xFF9AA3B5)
private val FieldText = Color(0xFFD5D9E2)
private val FieldHint = Color(0xFF8A94A6)
private val FieldLine = Color(0xFF2E3855)
private val ErrorRed = Color(0xFFFF6B6B)

private val CoverHeight = 210.dp                // khối màu trơn
private val PanelTop = 170.dp                   // khung thông tin bắt đầu từ đây (đè lên khối màu 40dp)
private val AvatarSize = 110.dp

private val PanelShape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
private val PanelBrush = Brush.verticalGradient(
    0f to Navy,
    0.45f to ScreenDark,
    1f to ScreenBlue
)
private val BackgroundBrush = Brush.verticalGradient(
    0f to ScreenDark,
    0.34f to ScreenDark,
    1f to ScreenBlue
)

// ---------------- Bản bọc: chọn giữa trang cá nhân và màn chỉnh sửa ----------------
// Khi làm backend: giữ `profile` trong ViewModel, gọi API trong onSave.
// ProfileScreenContent và EditProfileScreen bên dưới giữ nguyên.

@Composable
fun ProfileScreen(
    profile: UserProfile,
    editing: Boolean,
    onEditingChange: (Boolean) -> Unit,
    onSave: (profile: UserProfile, newPassword: String) -> Unit,
    onLogoutClick: () -> Unit,
    modifier: Modifier = Modifier,
    statusMessage: String? = null,
    isAdmin: Boolean = false,
    onOpenAdminClick: () -> Unit = {},
    onPickAvatarUri: (Uri) -> Unit = {},
    onCaptureAvatarBitmap: (Bitmap) -> Unit = {},
    onRemoveAvatar: () -> Unit = {}
) {
    if (editing) {
        EditProfileScreen(
            profile = profile,
            onBackClick = { onEditingChange(false) },
            onDoneClick = { updated, newPassword ->
                onSave(updated, newPassword)
                onEditingChange(false)
            },
            onPickAvatarUri = onPickAvatarUri,
            onCaptureAvatarBitmap = onCaptureAvatarBitmap,
            onRemoveAvatar = onRemoveAvatar,
            modifier = modifier
        )
    } else {
        ProfileScreenContent(
            profile = profile,
            onEditClick = { onEditingChange(true) },
            onLogoutClick = onLogoutClick,
            statusMessage = statusMessage,
            isAdmin = isAdmin,
            onOpenAdminClick = onOpenAdminClick,
            modifier = modifier
        )
    }
}

// ---------------- Giao diện trang cá nhân (không giữ dữ liệu) ----------------

@Composable
fun ProfileScreenContent(
    profile: UserProfile,
    onEditClick: () -> Unit,
    onLogoutClick: () -> Unit,
    modifier: Modifier = Modifier,
    statusMessage: String? = null,
    isAdmin: Boolean = false,
    onOpenAdminClick: () -> Unit = {}
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundBrush)
    ) {
        // Khối màu trơn phía trên (như ảnh bìa trang cá nhân)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(CoverHeight)
                .background(CoverColor)
        )

        // Khung thông tin: giống khung thông tin của màn Đề xuất
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = PanelTop)
                .clip(PanelShape)
                .background(PanelBrush)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(top = AvatarSize / 2 + 14.dp, bottom = 140.dp),   // đáy chừa chỗ cho thanh điều hướng
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = profile.userName,
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = profile.bio,
                color = SubText,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Nút chỉnh sửa thông tin
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
                    .clickable(onClick = onEditClick)
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Chỉnh sửa thông tin",
                    color = Color.White,
                    fontSize = 13.sp
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Khung giới thiệu
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Navy)
                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
                    .padding(16.dp)
            ) {
                Text(
                    text = "Giới thiệu",
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = profile.about.ifBlank { "Chưa có giới thiệu" },
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 14.sp,
                    lineHeight = 22.sp
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            if (!statusMessage.isNullOrBlank()) {
                Text(
                    text = statusMessage,
                    color = Color(0xFFFFE347),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }

            if (isAdmin) {
                Button(
                    onClick = onOpenAdminClick,
                    modifier = Modifier
                        .fillMaxWidth(0.8f)
                        .height(44.dp),
                    shape = RoundedCornerShape(15.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF4F3FC8),
                        contentColor = Color.White
                    ),
                    elevation = ButtonDefaults.buttonElevation(0.dp)
                ) {
                    Text(
                        text = "Quản trị hệ thống (Admin)",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            // Nút Đăng xuất
            Button(
                onClick = onLogoutClick,
                modifier = Modifier
                    .fillMaxWidth(0.8f)
                    .height(44.dp),
                shape = RoundedCornerShape(15.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = YellowButton,
                    contentColor = YellowButtonText
                ),
                elevation = ButtonDefaults.buttonElevation(0.dp)
            ) {
                Text(
                    text = "Đăng xuất",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        // Ảnh đại diện: nằm đè lên đường giao giữa khối màu và khung thông tin
        Avatar(
            profile = profile,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = PanelTop - AvatarSize / 2)
        )
    }
}

/** Ảnh đại diện tròn. Chưa có link ảnh thì hiện chữ cái đầu của tên. */
@Composable
private fun Avatar(profile: UserProfile, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(AvatarSize)
            .clip(CircleShape)
            .background(Navy)
            .border(2.dp, Color.White.copy(alpha = 0.85f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (profile.avatarUrl.isNotBlank()) {
            AsyncImage(
                model = profile.avatarUrl,
                contentDescription = "Ảnh đại diện",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Text(
                text = profile.userName.trim().firstOrNull()?.uppercase() ?: "?",
                color = Color.White,
                fontSize = 44.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

// ---------------- Màn chỉnh sửa thông tin (theo Figma) ----------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileScreen(
    profile: UserProfile,
    onBackClick: () -> Unit,
    onDoneClick: (profile: UserProfile, newPassword: String) -> Unit,
    modifier: Modifier = Modifier,
    onPickAvatarUri: (Uri) -> Unit = {},
    onCaptureAvatarBitmap: (Bitmap) -> Unit = {},
    onRemoveAvatar: () -> Unit = {}
) {
    var name by rememberSaveable { mutableStateOf(profile.userName) }
    var phone by rememberSaveable { mutableStateOf(profile.phone) }
    var email by rememberSaveable { mutableStateOf(profile.email) }
    var bio by rememberSaveable { mutableStateOf(profile.bio) }
    var about by rememberSaveable { mutableStateOf(profile.about) }
    var password by rememberSaveable { mutableStateOf("") }
    var confirm by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var showError by rememberSaveable { mutableStateOf(false) }
    var showAvatarSheet by rememberSaveable { mutableStateOf(false) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onPickAvatarUri(uri)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bmp ->
        if (bmp != null) {
            onCaptureAvatarBitmap(bmp)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Navy)
            .statusBarsPadding()
    ) {
        // Mũi tên quay lại
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
        ) {
            RemoteIcon(
                url = AssetLinks.BACK,
                size = 26.dp,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 24.dp)
                    .clickable(onClick = onBackClick),
                contentDescription = "Quay lại"
            )
        }

        // Các ô nhập (cuộn được khi bàn phím mở)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Avatar(
                profile = profile.copy(userName = name),
                modifier = Modifier.clickable { showAvatarSheet = true }
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Chạm để đổi ảnh đại diện",
                color = YellowButton,
                fontSize = 12.sp,
                modifier = Modifier.clickable { showAvatarSheet = true }
            )

            Spacer(modifier = Modifier.height(24.dp))

            UnderlineField(
                value = name,
                onValueChange = { name = it },
                placeholder = "Tên tài khoản"
            )
            UnderlineField(
                value = phone,
                onValueChange = { phone = it },
                placeholder = "Số điện thoại",
                keyboardType = KeyboardType.Phone
            )
            UnderlineField(
                value = email,
                onValueChange = { email = it },
                placeholder = "Email",
                keyboardType = KeyboardType.Email
            )
            UnderlineField(
                value = bio,
                onValueChange = { bio = it },
                placeholder = "Tiểu sử"
            )
            UnderlineField(
                value = about,
                onValueChange = { about = it },
                placeholder = "Giới thiệu",
                singleLine = false
            )
            UnderlineField(
                value = password,
                onValueChange = { password = it; showError = false },
                placeholder = "Mật khẩu mới (bỏ trống nếu không đổi)",
                isPassword = true,
                passwordVisible = passwordVisible,
                onToggleVisible = { passwordVisible = !passwordVisible }
            )
            UnderlineField(
                value = confirm,
                onValueChange = { confirm = it; showError = false },
                placeholder = "Xác nhận mật khẩu",
                isPassword = true,
                passwordVisible = passwordVisible
            )

            if (showError) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Mật khẩu xác nhận không khớp",
                    color = ErrorRed,
                    fontSize = 13.sp,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }

        // Nút Đã xong
        Button(
            onClick = {
                if (password != confirm) {
                    showError = true
                } else {
                    onDoneClick(
                        profile.copy(
                            userName = name.trim().ifBlank { profile.userName },
                            phone = phone.trim(),
                            email = email.trim(),
                            bio = bio.trim(),
                            about = about.trim()
                        ),
                        password
                    )
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 26.dp)
                .padding(top = 8.dp, bottom = 24.dp)
                .height(48.dp),
            shape = RoundedCornerShape(24.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = YellowButton,
                contentColor = YellowButtonText
            ),
            elevation = ButtonDefaults.buttonElevation(0.dp)
        ) {
            Text(
                text = "Đã xong",
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }

    // Bottom Sheet "Chỉnh sửa ảnh" khớp 100% Frame 127:143 trên Figma
    if (showAvatarSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAvatarSheet = false },
            containerColor = Color(0xFF111827),
            contentColor = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = "Ảnh đại diện",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 14.dp)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            showAvatarSheet = false
                            galleryLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                        .padding(vertical = 14.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = YellowButton)
                    Spacer(modifier = Modifier.width(14.dp))
                    Text("Tải ảnh lên từ thư viện", color = Color.White, fontSize = 16.sp)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            showAvatarSheet = false
                            cameraLauncher.launch(null)
                        }
                        .padding(vertical = 14.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, tint = Color(0xFF2D9CFF))
                    Spacer(modifier = Modifier.width(14.dp))
                    Text("Chụp ảnh mới", color = Color.White, fontSize = 16.sp)
                }

                if (profile.avatarUrl.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                showAvatarSheet = false
                                onRemoveAvatar()
                            }
                            .padding(vertical = 14.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = ErrorRed)
                        Spacer(modifier = Modifier.width(14.dp))
                        Text("Gỡ ảnh hiện tại", color = ErrorRed, fontSize = 16.sp)
                    }
                }
            }
        }
    }
}

/** Ô nhập chỉ có đường kẻ dưới (theo Figma). Mật khẩu có thể kèm icon con mắt. */
@Composable
private fun UnderlineField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    isPassword: Boolean = false,
    passwordVisible: Boolean = false,
    onToggleVisible: (() -> Unit)? = null
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 18.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.weight(1f),
                singleLine = singleLine,
                maxLines = if (singleLine) 1 else 4,
                textStyle = TextStyle(color = FieldText, fontSize = 15.sp),
                cursorBrush = SolidColor(Color.White),
                visualTransformation = if (isPassword && !passwordVisible) {
                    PasswordVisualTransformation()
                } else {
                    VisualTransformation.None
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (isPassword) KeyboardType.Password else keyboardType
                ),
                decorationBox = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) {
                            Text(text = placeholder, color = FieldHint, fontSize = 15.sp)
                        }
                        innerTextField()
                    }
                }
            )

            if (onToggleVisible != null) {
                Spacer(modifier = Modifier.width(8.dp))
                RemoteIcon(
                    url = if (passwordVisible) ICON_EYE_OFF else ICON_EYE,
                    size = 22.dp,
                    modifier = Modifier.clickable(onClick = onToggleVisible),
                    contentDescription = "Hiện / ẩn mật khẩu"
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(FieldLine)
        )
    }
}