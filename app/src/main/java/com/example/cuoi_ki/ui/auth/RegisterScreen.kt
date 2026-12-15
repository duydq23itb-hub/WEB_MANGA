package com.example.cuoi_ki.ui.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.example.cuoi_ki.ui.theme.*

// ---- Link icon (Supabase). Icon nào chưa có thì upload và đổi tên file ở đây ----
private const val ASSET_BASE =
    "https://fcohsizpvtutziwiflub.supabase.co/storage/v1/object/public/private_assets/"

private const val ICON_USER_URL = ASSET_BASE + "ic_user.png"
private const val ICON_MAIL_URL = ASSET_BASE + "ic_mail.png"
private const val ICON_LOCK_URL = ASSET_BASE + "ic_lock.png"
private const val ICON_EYE_URL = ASSET_BASE + "ic_eye.png"
private const val ICON_EYE_OFF_URL = ASSET_BASE + "ic_eye_off.png"
private const val ICON_CHECK_URL = ASSET_BASE + "ic_check.png"
private const val ICON_SOCIAL_1_URL = ASSET_BASE + "ic_facebook.png"   // ô tròn đầu tiên (trong Figma đang để trống)
private const val ICON_GOOGLE_URL = ASSET_BASE + "ic_google.png"
private const val ICON_X_URL = ASSET_BASE + "ic_x.png"


@Composable
fun RegisterScreen(
    onRegisterClick: (username: String, email: String, password: String) -> Unit = { _, _, _ -> },
    onForgotPasswordClick: () -> Unit = {},
    onLoginClick: () -> Unit = {},
    onSocialOneClick: () -> Unit = {},
    onGoogleClick: () -> Unit = {},
    onXClick: () -> Unit = {},
    isLoading: Boolean = false,
    errorMessage: String? = null,
    infoMessage: String? = null
) {
    var username by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var rememberMe by remember { mutableStateOf(true) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ScreenBg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 96.dp)
                .navigationBarsPadding()
                .imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Tiêu đề
            Text(
                text = "REGISTER",
                color = Color.White,
                fontSize = 40.sp,
                fontWeight = FontWeight.Black
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Hãy cùng tạo ra vương quốc truyện tranh của riêng bạn",
                color = Color.White,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 260.dp)
            )

            Spacer(modifier = Modifier.height(60.dp))

            // Tên đăng nhập
            RegisterField(
                value = username,
                onValueChange = { username = it },
                placeholder = "Tên đăng nhập",
                leadingIconUrl = ICON_USER_URL,
                modifier = Modifier.padding(horizontal = 35.dp)
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Email
            RegisterField(
                value = email,
                onValueChange = { email = it },
                placeholder = "user@mail.com",
                leadingIconUrl = ICON_MAIL_URL,
                keyboardType = KeyboardType.Email,
                modifier = Modifier.padding(horizontal = 35.dp)
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Mật khẩu
            RegisterField(
                value = password,
                onValueChange = { password = it },
                placeholder = "Mật khẩu",
                leadingIconUrl = ICON_LOCK_URL,
                isPassword = true,
                passwordVisible = passwordVisible,
                trailingIconUrl = if (passwordVisible) ICON_EYE_OFF_URL else ICON_EYE_URL,
                onTrailingClick = { passwordVisible = !passwordVisible },
                modifier = Modifier.padding(horizontal = 35.dp)
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Lưu lại tài khoản + Quên mật khẩu
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 35.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.clickable { rememberMe = !rememberMe },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (rememberMe) {
                        RegisterIcon(url = ICON_CHECK_URL, size = 21.dp)
                    } else {
                        Box(
                            modifier = Modifier
                                .size(21.dp)
                                .border(1.5.dp, Color.White, CircleShape)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Lưu lại tài khoản",
                        color = Color.White,
                        fontSize = 13.sp
                    )
                }

                Text(
                    text = "Quên mật khẩu ?",
                    color = Color.White,
                    fontSize = 13.sp,
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier.clickable(onClick = onForgotPasswordClick)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (!errorMessage.isNullOrBlank() || !infoMessage.isNullOrBlank()) {
                Text(
                    text = errorMessage ?: infoMessage.orEmpty(),
                    color = if (!errorMessage.isNullOrBlank()) Color(0xFFFF6B6B) else Color(0xFFFFE347),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 35.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            // Nút Đăng kí: 336 x 48, bo góc 15
            Button(
                onClick = { if (!isLoading) onRegisterClick(username, email, password) },
                enabled = !isLoading,
                modifier = Modifier
                    .fillMaxWidth(336f / 393f)
                    .height(48.dp),
                shape = RoundedCornerShape(15.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = YellowButton,
                    contentColor = YellowButtonText
                ),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                elevation = ButtonDefaults.buttonElevation(0.dp)
            ) {
                Text(
                    text = if (isLoading) "Đang tạo tài khoản..." else "Đăng kí",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            // Đẩy phần "Hoặc đăng nhập" xuống dưới
            Spacer(modifier = Modifier.weight(1f))

            // ---- Hoặc đăng nhập ----
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 40.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(1.dp)
                        .background(Color.White)
                )
                Text(
                    text = "Hoặc đăng nhập",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    fontStyle = FontStyle.Italic,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(1.dp)
                        .background(Color.White)
                )
            }

            Spacer(modifier = Modifier.height(42.dp))

            // 3 nút mạng xã hội
            Row(horizontalArrangement = Arrangement.spacedBy(38.dp)) {
                SocialButton(iconUrl = ICON_SOCIAL_1_URL, onClick = onSocialOneClick)
                SocialButton(iconUrl = ICON_GOOGLE_URL, onClick = onGoogleClick)
                SocialButton(iconUrl = ICON_X_URL, onClick = onXClick)
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Đã có tài khoản? Đăng nhập tại đây
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Đã có tài khoản? ",
                    color = Color.White,
                    fontSize = 13.sp
                )
                Text(
                    text = "Đăng nhập tại đây",
                    color = Color.White,
                    fontSize = 13.sp,
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier.clickable(onClick = onLoginClick)
                )
            }

            Spacer(modifier = Modifier.height(30.dp))
        }
    }
}

/** Nút tròn đăng nhập bằng mạng xã hội (44dp, nền xám nhạt). */
@Composable
private fun SocialButton(iconUrl: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(SocialCircle)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        RegisterIcon(url = iconUrl, size = 24.dp)
    }
}

/** Icon tải từ link. Chưa có ảnh/đang lỗi thì hiện ô trắng mờ để thấy vị trí. */
@Composable
private fun RegisterIcon(
    url: String,
    size: Dp,
    modifier: Modifier = Modifier,
    contentDescription: String? = null
) {
    AsyncImage(
        model = url,
        contentDescription = contentDescription,
        modifier = modifier.size(size),
        contentScale = ContentScale.Fit,
        placeholder = ColorPainter(Color.White.copy(alpha = 0.25f)),
        error = ColorPainter(Color.White.copy(alpha = 0.25f))
    )
}

/** Ô nhập: icon bên trái, chữ gợi ý nghiêng, (tuỳ chọn) icon con mắt bên phải. */
@Composable
private fun RegisterField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leadingIconUrl: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    isPassword: Boolean = false,
    passwordVisible: Boolean = false,
    trailingIconUrl: String? = null,
    onTrailingClick: () -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(FieldFill)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RegisterIcon(url = leadingIconUrl, size = 26.dp)

        Spacer(modifier = Modifier.width(18.dp))

        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f),
            singleLine = true,
            textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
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
                        Text(
                            text = placeholder,
                            color = FieldHint,
                            fontSize = 16.sp,
                            fontStyle = FontStyle.Italic
                        )
                    }
                    innerTextField()
                }
            }
        )

        if (trailingIconUrl != null) {
            RegisterIcon(
                url = trailingIconUrl,
                size = 24.dp,
                modifier = Modifier.clickable(onClick = onTrailingClick)
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 393, heightDp = 812)
@Composable
private fun RegisterScreenPreview() {
    RegisterScreen()
}