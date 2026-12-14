package com.example.cuoi_ki

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.example.cuoi_ki.ui.auth.LoginScreen
import com.example.cuoi_ki.ui.auth.RegisterScreen
import com.example.cuoi_ki.ui.auth.WelcomeScreen
import com.example.cuoi_ki.ui.main.MainScreen
import com.example.cuoi_ki.ui.theme.Cuoi_kiTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Cuoi_kiTheme {
                var screen by rememberSaveable { mutableStateOf("welcome") }

                // Ở màn đăng nhập / đăng kí, bấm Back của điện thoại thì về Welcome
                BackHandler(enabled = screen == "login" || screen == "register") {
                    screen = "welcome"
                }

                when (screen) {
                    "welcome" -> WelcomeScreen(
                        onLoginClick = { screen = "login" },
                        onRegisterClick = { screen = "register" }
                    )

                    "login" -> LoginScreen(
                        onBackClick = { screen = "welcome" },
                        onLoginClick = { username, password ->
                            // TODO: kiểm tra tài khoản, thành công mới chuyển màn
                            screen = "main"
                        },
                        onRegisterClick = { screen = "register" }
                    )

                    "register" -> RegisterScreen(
                        onRegisterClick = { username, email, password ->
                            // TODO: gọi đăng kí, thành công thì về màn đăng nhập
                            screen = "login"
                        },
                        onLoginClick = { screen = "login" }
                    )

                    // Đăng xuất từ Trang cá nhân thì về màn Welcome
                    "main" -> MainScreen(onLogout = { screen = "welcome" })
                }
            }
        }
    }
}