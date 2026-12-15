package com.example.cuoi_ki.data.repository

import com.example.cuoi_ki.data.SupabaseClientProvider
import com.example.cuoi_ki.data.model.ProfileDto
import com.example.cuoi_ki.ui.profile.UserProfile
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.postgrest.from
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

sealed interface RegisterResult {
    data class SuccessLoggedIn(val profile: ProfileDto) : RegisterResult
    data class SuccessVerifyEmail(val message: String) : RegisterResult
    data class Error(val message: String) : RegisterResult
}

class AuthRepository {
    private val client = SupabaseClientProvider.client

    fun currentUserId(): String? = client.auth.currentUserOrNull()?.id

    /**
     * Khôi phục phiên đăng nhập nếu người dùng đã chọn "Lưu lại tài khoản" trước đó
     */
    suspend fun restoreSessionProfile(): ProfileDto? {
        return try {
            client.auth.awaitInitialization()
            val user = client.auth.currentUserOrNull() ?: return null
            fetchOrCreateProfile(user.id, user.email.orEmpty())
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Đăng ký tài khoản mới (Khớp RegisterScreen: username, email, password)
     */
    suspend fun register(username: String, email: String, password: String): RegisterResult {
        val cleanUser = username.trim()
        val cleanEmail = email.trim()

        if (cleanUser.isBlank() || cleanEmail.isBlank() || password.isBlank()) {
            return RegisterResult.Error("Vui lòng nhập đầy đủ Tên đăng nhập, Email và Mật khẩu.")
        }
        if (!cleanEmail.contains("@")) {
            return RegisterResult.Error("Định dạng Email không hợp lệ.")
        }
        if (password.length < 6) {
            return RegisterResult.Error("Mật khẩu phải có ít nhất 6 ký tự.")
        }

        return try {
            // 1. Kiểm tra trùng username trong bảng profiles (nếu bảng đã được tạo)
            val existing = runCatching {
                client.from("profiles")
                    .select { filter { eq("username", cleanUser) } }
                    .decodeList<ProfileDto>()
            }.getOrDefault(emptyList())

            if (existing.isNotEmpty()) {
                return RegisterResult.Error("Tên đăng nhập '$cleanUser' đã được sử dụng.")
            }

            // 2. Đăng ký trên Supabase Auth kèm metadata username để Trigger SQL tự tạo hồ sơ
            client.auth.signUpWith(Email) {
                this.email = cleanEmail
                this.password = password
                this.data = buildJsonObject {
                    put("username", cleanUser)
                    put("full_name", cleanUser)
                }
            }

            val currentUser = client.auth.currentUserOrNull()
            val session = client.auth.currentSessionOrNull()
            if (session != null && currentUser != null) {
                val profile = fetchOrCreateProfile(currentUser.id, cleanEmail, cleanUser)
                RegisterResult.SuccessLoggedIn(profile)
            } else {
                RegisterResult.SuccessVerifyEmail(
                    "Đăng ký thành công! Vui lòng kiểm tra email để xác nhận tài khoản (hoặc tắt Confirm Email trên Supabase Auth)."
                )
            }
        } catch (e: Exception) {
            RegisterResult.Error(translateAuthError(e.message))
        }
    }

    /**
     * Đăng nhập bằng Tên đăng nhập HOẶC Email (Khớp LoginScreen.kt)
     */
    suspend fun login(usernameOrEmail: String, password: String): Result<ProfileDto> {
        val input = usernameOrEmail.trim()
        if (input.isBlank() || password.isBlank()) {
            return Result.failure(Exception("Vui lòng nhập Tên đăng nhập và Mật khẩu."))
        }

        return try {
            val emailToLogin = if (input.contains("@")) {
                input
            } else {
                val matched = client.from("profiles")
                    .select { filter { eq("username", input) } }
                    .decodeList<ProfileDto>()
                    .firstOrNull()
                    ?: return Result.failure(
                        Exception("Không tìm thấy tên đăng nhập '$input'. Hãy kiểm tra lại hoặc nhập Email.")
                    )
                matched.email
            }

            client.auth.signInWith(Email) {
                this.email = emailToLogin
                this.password = password
            }

            val uid = client.auth.currentUserOrNull()?.id
                ?: return Result.failure(Exception("Không lấy được phiên đăng nhập."))

            Result.success(fetchOrCreateProfile(uid, emailToLogin, input))
        } catch (e: Exception) {
            Result.failure(Exception(translateAuthError(e.message)))
        }
    }

    /**
     * Quên mật khẩu - gửi link đặt lại mật khẩu về Email
     */
    suspend fun sendPasswordReset(usernameOrEmail: String): Result<String> {
        val input = usernameOrEmail.trim()
        if (input.isBlank()) {
            return Result.failure(Exception("Hãy nhập Tên đăng nhập hoặc Email vào ô Tên đăng nhập trước khi bấm Quên mật khẩu."))
        }
        return try {
            val targetEmail = if (input.contains("@")) {
                input
            } else {
                client.from("profiles")
                    .select { filter { eq("username", input) } }
                    .decodeList<ProfileDto>()
                    .firstOrNull()?.email
                    ?: return Result.failure(Exception("Không tìm thấy tài khoản '$input'."))
            }
            client.auth.resetPasswordForEmail(targetEmail)
            Result.success("Đã gửi email đặt lại mật khẩu tới $targetEmail!")
        } catch (e: Exception) {
            Result.failure(Exception(translateAuthError(e.message)))
        }
    }

    /**
     * Cập nhật Trang cá nhân & Đổi mật khẩu (Khớp EditProfileScreen trong ProfileScreen.kt)
     */
    suspend fun updateProfile(updated: UserProfile, newPassword: String): Result<ProfileDto> {
        val uid = currentUserId() ?: return Result.failure(Exception("Bạn chưa đăng nhập."))
        return try {
            client.from("profiles").update(
                {
                    set("full_name", updated.userName.trim())
                    set("phone", updated.phone.trim())
                    set("email", updated.email.trim())
                    set("bio", updated.bio.trim())
                    set("about", updated.about.trim())
                    set("avatar_url", updated.avatarUrl.trim())
                }
            ) {
                filter { eq("id", uid) }
            }

            if (newPassword.isNotBlank()) {
                if (newPassword.length < 6) {
                    return Result.failure(Exception("Mật khẩu mới phải từ 6 ký tự trở lên."))
                }
                client.auth.updateUser {
                    password = newPassword
                }
            }

            val refreshed = fetchOrCreateProfile(uid, updated.email)
            Result.success(refreshed)
        } catch (e: Exception) {
            Result.failure(Exception(translateAuthError(e.message)))
        }
    }

    suspend fun logout() {
        runCatching { client.auth.signOut() }
    }

    private suspend fun fetchOrCreateProfile(
        uid: String,
        email: String,
        fallbackUsername: String = ""
    ): ProfileDto {
        val existing = runCatching {
            client.from("profiles")
                .select { filter { eq("id", uid) } }
                .decodeList<ProfileDto>()
                .firstOrNull()
        }.getOrNull()

        if (existing != null) return existing

        val generatedUsername = fallbackUsername
            .takeIf { it.isNotBlank() && !it.contains("@") }
            ?: email.substringBefore("@").ifBlank { "user_${uid.take(5)}" }

        val created = ProfileDto(
            id = uid,
            username = generatedUsername,
            fullName = generatedUsername,
            email = email,
            bio = "Mê đọc truyện và nghe truyện mỗi ngày.",
            about = "Đang khám phá thế giới truyện trên DrawnRealm.",
            role = if (generatedUsername.equals("admin", ignoreCase = true)) "ADMIN" else "USER"
        )
        runCatching { client.from("profiles").upsert(created) }
        return created
    }

    private fun translateAuthError(raw: String?): String {
        val msg = raw.orEmpty()
        return when {
            msg.contains("Invalid login credentials", ignoreCase = true) ->
                "Sai tên đăng nhập hoặc mật khẩu!"
            msg.contains("Email not confirmed", ignoreCase = true) ->
                "Tài khoản chưa xác nhận Email! Vui lòng mở hộp thư hoặc tắt 'Confirm email' trên Supabase."
            msg.contains("User already registered", ignoreCase = true) ->
                "Email này đã được đăng ký!"
            msg.contains("PGRST205", ignoreCase = true) || msg.contains("profiles", ignoreCase = true) ->
                "Chưa chạy file supabase_setup.sql trên Supabase SQL Editor!"
            msg.isBlank() -> "Đã xảy ra lỗi kết nối mạng."
            else -> msg
        }
    }
}
