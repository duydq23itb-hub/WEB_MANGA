package com.example.cuoi_ki

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.cuoi_ki.ui.auth.LoginScreen
import com.example.cuoi_ki.ui.auth.RegisterScreen
import com.example.cuoi_ki.ui.auth.WelcomeScreen
import com.example.cuoi_ki.ui.main.MainScreen
import com.example.cuoi_ki.ui.theme.Cuoi_kiTheme
import com.example.cuoi_ki.viewmodel.AppViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Cuoi_kiTheme {
                val appViewModel: AppViewModel = viewModel()
                val uiState by appViewModel.uiState.collectAsStateWithLifecycle()
                var screen by rememberSaveable { mutableStateOf("welcome") }

                // Tự động vào thẳng màn hình chính nếu phiên đăng nhập ("Lưu lại tài khoản") còn hiệu lực
                LaunchedEffect(uiState.isCheckingSession, uiState.isLoggedIn) {
                    if (!uiState.isCheckingSession && uiState.isLoggedIn && screen == "welcome") {
                        screen = "main"
                    }
                }

                // Ở màn đăng nhập / đăng kí, bấm Back của điện thoại thì về Welcome
                BackHandler(enabled = screen == "login" || screen == "register") {
                    appViewModel.clearAuthMessages()
                    screen = "welcome"
                }

                if (uiState.isCheckingSession) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF0A112C)),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = Color(0xFFF5C518))
                    }
                } else {
                    when (screen) {
                        "welcome" -> WelcomeScreen(
                            onLoginClick = {
                                appViewModel.clearAuthMessages()
                                screen = "login"
                            },
                            onRegisterClick = {
                                appViewModel.clearAuthMessages()
                                screen = "register"
                            }
                        )

                        "login" -> LoginScreen(
                            onBackClick = {
                                appViewModel.clearAuthMessages()
                                screen = "welcome"
                            },
                            onLoginWithRemember = { username, password, rememberMe ->
                                appViewModel.login(username, password, rememberMe) {
                                    screen = "main"
                                }
                            },
                            onForgotPasswordWithInput = { input ->
                                appViewModel.forgotPassword(input)
                            },
                            onRegisterClick = {
                                appViewModel.clearAuthMessages()
                                screen = "register"
                            },
                            isLoading = uiState.authLoading,
                            errorMessage = uiState.authError,
                            infoMessage = uiState.authInfo
                        )

                        "register" -> RegisterScreen(
                            onRegisterClick = { username, email, password ->
                                appViewModel.register(
                                    username = username,
                                    email = email,
                                    password = password,
                                    onNavigateToLogin = { screen = "login" },
                                    onLoggedInDirectly = { screen = "main" }
                                )
                            },
                            onLoginClick = {
                                appViewModel.clearAuthMessages()
                                screen = "login"
                            },
                            isLoading = uiState.authLoading,
                            errorMessage = uiState.authError,
                            infoMessage = uiState.authInfo
                        )

                        "main" -> MainScreen(
                            appViewModel = appViewModel,
                            onLogout = {
                                appViewModel.logout {
                                    screen = "welcome"
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
