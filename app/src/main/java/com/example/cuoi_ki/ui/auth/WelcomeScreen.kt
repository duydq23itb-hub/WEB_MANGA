package com.example.cuoi_ki.ui.auth

import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.example.cuoi_ki.ui.theme.*

private const val LOGO_URL =
    "https://fcohsizpvtutziwiflub.supabase.co/storage/v1/object/public/private_assets/logo.png"

private const val BG_URL =
    "https://fcohsizpvtutziwiflub.supabase.co/storage/v1/object/public/private_assets/bg_welcome.png"

// Lớp phủ trên ảnh nền: Fill 0A112C, opacity 80% (theo Figma). 0xCC = 80%
private val BgOverlay = Color(0xCC0A112C)

@Composable
fun WelcomeScreen(
    onLoginClick: () -> Unit = {},
    onRegisterClick: () -> Unit = {}
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            // Lớp 1: gradient nền, hiện ra trong lúc ảnh nền đang tải
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.20f to Bg20,
                            0.52f to Bg52,
                            0.81f to Bg81,
                            1.00f to Bg100
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.36f),
                        radius = size.height * 0.55f
                    )
                )
            }
    ) {
        // Lớp 2: ảnh nền collage bìa truyện (tải từ Supabase)
        AsyncImage(
            model = BG_URL,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            onError = { Log.e("Background", "Load lỗi: ${it.result.throwable}") }
        )

        // Lớp 3: lớp phủ màu mờ để làm tối ảnh nền
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(BgOverlay)
        )

        // Lớp 4: nội dung
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Logo: đáy logo cách nút Đăng nhập khoảng 60dp
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(bottom = 60.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                AsyncImage(
                    model = LOGO_URL,
                    contentDescription = "DrawnRealm",
                    modifier = Modifier.size(width = 213.dp, height = 245.dp),
                    contentScale = ContentScale.Fit,
                    placeholder = ColorPainter(Color.Gray),   // ô xám = đang tải
                    error = ColorPainter(Color.Red),          // ô đỏ = tải lỗi
                    onError = { Log.e("Logo", "Load lỗi: ${it.result.throwable}") }
                )
            }

            // Nút Đăng nhập: 294 x 55, bo góc 20
            Button(
                onClick = onLoginClick,
                modifier = Modifier
                    .fillMaxWidth(294f / 375f)
                    .height(55.dp),
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = LoginFill,
                    contentColor = LoginText
                ),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                elevation = ButtonDefaults.buttonElevation(0.dp)
            ) {
                Text(
                    text = "Đăng nhập",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Nút Đăng kí: 294 x 52, bo góc 20
            Button(
                onClick = onRegisterClick,
                modifier = Modifier
                    .fillMaxWidth(294f / 375f)
                    .height(52.dp),
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = RegisterFill,
                    contentColor = RegisterText
                ),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                elevation = ButtonDefaults.buttonElevation(0.dp)
            ) {
                Text(
                    text = "Đăng kí",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(130.dp))
        }
    }
}

@Preview(showBackground = true, widthDp = 375, heightDp = 812)
@Composable
private fun WelcomeScreenPreview() {
    WelcomeScreen()
}