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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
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
import androidx.compose.ui.text.font.FontFamily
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

// ---- Link ảnh (Supabase). Icon nào chưa có thì bạn upload và đổi tên file ở đây ----
private const val ASSET_BASE =
    "https://fcohsizpvtutziwiflub.supabase.co/storage/v1/object/public/private_assets/"

private const val BG_URL = ASSET_BASE + "bg_welcome.png"
private const val ICON_BACK_URL = ASSET_BASE + "ic_back.png"
private const val ICON_USER_URL = ASSET_BASE + "ic_user.png"
private const val ICON_LOCK_URL = ASSET_BASE + "ic_lock.png"
private const val ICON_EYE_URL = ASSET_BASE + "ic_eye.png"
private const val ICON_EYE_OFF_URL = ASSET_BASE + "ic_eye_off.png"
private const val ICON_CHECK_URL = ASSET_BASE + "ic_check.png"

// Hình ảnh phía trên bị cắt cong ở mép dưới (chỉnh các hệ số 0.62 / 0.88... nếu muốn cong khác)
private val TopCurveShape = GenericShape { size, _ ->
    moveTo(0f, 0f)
    lineTo(size.width, 0f)
    lineTo(size.width, size.height * 0.62f)
    cubicTo(
        size.width * 0.75f, size.height * 0.94f,
        size.width * 0.35f, size.height * 0.98f,
        0f, size.height * 0.88f
    )
    close()
}

@Composable
fun LoginScreen(
    onBackClick: () -> Unit = {},
    onLoginClick: (username: String, password: String) -> Unit = { _, _ -> },
    onLoginWithRemember: ((username: String, password: String, rememberMe: Boolean) -> Unit)? = null,
    onForgotPasswordClick: () -> Unit = {},
    onForgotPasswordWithInput: ((usernameOrEmail: String) -> Unit)? = null,
    onRegisterClick: () -> Unit = {},
    isLoading: Boolean = false,
    errorMessage: String? = null,
    infoMessage: String? = null
) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var rememberMe by remember { mutableStateOf(true) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ScreenBg)
    ) {
        // Ảnh phía trên (cắt cong ở mép dưới) + lớp phủ mờ
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .clip(TopCurveShape)
        ) {
            AsyncImage(
                model = BG_URL,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(TopImageOverlay)
            )
        }

        // Nút quay lại
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(start = 16.dp, top = 12.dp)
                .size(50.dp)
                .clip(CircleShape)
                .background(ScreenBg.copy(alpha = 0.85f))
                .clickable(onClick = onBackClick),
            contentAlignment = Alignment.Center
        ) {
            RemoteIcon(url = ICON_BACK_URL, size = 24.dp, contentDescription = "Quay lại")
        }

        // Nội dung chính
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 288.dp)
                .navigationBarsPadding()
                .imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Welcome back",
                color = Color.White,
                fontSize = 42.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Serif
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Hãy đăng nhập và tận hưởng vương quốc của riêng bạn",
                color = Color.White,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 250.dp)
            )

            Spacer(modifier = Modifier.height(60.dp))

            // Tên đăng nhập
            AuthTextField(
                value = username,
                onValueChange = { username = it },
                placeholder = "Tên đăng nhập",
                leadingIconUrl = ICON_USER_URL,
                modifier = Modifier.padding(horizontal = 34.dp)
            )

            Spacer(modifier = Modifier.height(27.dp))

            // Mật khẩu
            AuthTextField(
                value = password,
                onValueChange = { password = it },
                placeholder = "Mật khẩu",
                leadingIconUrl = ICON_LOCK_URL,
                isPassword = true,
                passwordVisible = passwordVisible,
                trailingIconUrl = if (passwordVisible) ICON_EYE_OFF_URL else ICON_EYE_URL,
                onTrailingClick = { passwordVisible = !passwordVisible },
                modifier = Modifier.padding(horizontal = 34.dp)
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Lưu lại tài khoản + Quên mật khẩu
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 34.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.clickable { rememberMe = !rememberMe },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (rememberMe) {
                        RemoteIcon(url = ICON_CHECK_URL, size = 21.dp)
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
                    modifier = Modifier.clickable {
                        if (onForgotPasswordWithInput != null) {
                            onForgotPasswordWithInput(username)
                        } else {
                            onForgotPasswordClick()
                        }
                    }
                )
            }

            if (!errorMessage.isNullOrBlank() || !infoMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = errorMessage ?: infoMessage.orEmpty(),
                    color = if (!errorMessage.isNullOrBlank()) Color(0xFFFF6B6B) else Color(0xFFFFE347),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 34.dp)
                )
            }

            // Đẩy nút đăng nhập xuống dưới
            Spacer(modifier = Modifier.weight(1f))

            // Nút Đăng nhập: 291 x 42, bo góc 15
            Button(
                onClick = {
                    if (!isLoading) {
                        if (onLoginWithRemember != null) {
                            onLoginWithRemember(username, password, rememberMe)
                        } else {
                            onLoginClick(username, password)
                        }
                    }
                },
                enabled = !isLoading,
                modifier = Modifier
                    .fillMaxWidth(291f / 375f)
                    .height(42.dp),
                shape = RoundedCornerShape(15.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = YellowButton,
                    contentColor = YellowButtonText
                ),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                elevation = ButtonDefaults.buttonElevation(0.dp)
            ) {
                Text(
                    text = if (isLoading) "Đang đăng nhập..." else "Đăng nhập",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            Spacer(modifier = Modifier.height(19.dp))

            // Chưa có tài khoản? Đăng kí tại đây
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Chưa có tài khoản? ",
                    color = Color.White,
                    fontSize = 13.sp
                )
                Text(
                    text = "Đăng kí tại đây",
                    color = Color.White,
                    fontSize = 13.sp,
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier.clickable(onClick = onRegisterClick)
                )
            }

            Spacer(modifier = Modifier.height(27.dp))
        }
    }
}

/** Icon tải từ link. Chưa có ảnh/đang lỗi thì hiện ô trắng mờ để thấy được vị trí. */
@Composable
private fun RemoteIcon(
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
private fun AuthTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leadingIconUrl: String,
    modifier: Modifier = Modifier,
    isPassword: Boolean = false,
    passwordVisible: Boolean = false,
    trailingIconUrl: String? = null,
    onTrailingClick: () -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(FieldFill)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RemoteIcon(url = leadingIconUrl, size = 26.dp)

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
                keyboardType = if (isPassword) KeyboardType.Password else KeyboardType.Text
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
            RemoteIcon(
                url = trailingIconUrl,
                size = 24.dp,
                modifier = Modifier.clickable(onClick = onTrailingClick)
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 375, heightDp = 812)
@Composable
private fun LoginScreenPreview() {
    LoginScreen()
}