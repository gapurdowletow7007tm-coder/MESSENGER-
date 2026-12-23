package com.globalchat.app.data

import com.globalchat.app.core.SupabaseClientProvider
import io.github.jan.supabase.auth.OtpType
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.providers.builtin.Email
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class AuthRepository {

    fun isConfigured(): Boolean = SupabaseClientProvider.isConfigured

    fun isLoggedIn(): Boolean {
        if (!SupabaseClientProvider.isConfigured) return false
        return runCatching {
            SupabaseClientProvider.client.auth.currentUserOrNull() != null
        }.getOrDefault(false)
    }

    fun currentUserEmail(): String {
        if (!SupabaseClientProvider.isConfigured) return "Demo Modu"
        return runCatching {
            SupabaseClientProvider.client.auth.currentUserOrNull()?.email ?: "Kullanıcı"
        }.getOrDefault("Kullanıcı")
    }

    suspend fun signUp(
        email: String,
        password: String,
        fullName: String,
        username: String
    ): Result<Unit> = runCatching {
        val cleanUser = username.trim().lowercase()
        require(fullName.trim().length >= 2) { "Lütfen ad ve soyadınızı girin." }
        require(cleanUser.matches(Regex("^[a-z0-9_]{3,24}$"))) {
            "Kullanıcı adı en az 3 karakter olmalı (sadece küçük harf, rakam ve _)."
        }
        require(email.contains("@")) { "Geçerli bir e-posta adresi girin." }
        require(password.length >= 6) { "Şifre en az 6 karakter olmalıdır." }

        SupabaseClientProvider.client.auth.signUpWith(Email) {
            this.email = email.trim()
            this.password = password
            data = buildJsonObject {
                put("full_name", fullName.trim())
                put("username", cleanUser)
            }
        }
    }

    suspend fun signIn(email: String, password: String): Result<Unit> = runCatching {
        require(email.isNotBlank() && password.isNotBlank()) { "E-posta ve şifre boş bırakılamaz." }
        SupabaseClientProvider.client.auth.signInWith(Email) {
            this.email = email.trim()
            this.password = password
        }
    }

    suspend fun signInWithGoogle(): Result<Unit> = runCatching {
        SupabaseClientProvider.client.auth.signInWith(Google)
    }

    suspend fun resendVerification(email: String): Result<Unit> = runCatching {
        SupabaseClientProvider.client.auth.resendEmail(OtpType.Email.SIGNUP, email.trim())
    }

    suspend fun sendPasswordReset(email: String): Result<Unit> = runCatching {
        require(email.isNotBlank()) { "Lütfen e-posta adresinizi girin." }
        SupabaseClientProvider.client.auth.resetPasswordForEmail(email.trim())
    }

    suspend fun signOut(): Result<Unit> = runCatching {
        if (SupabaseClientProvider.isConfigured) {
            SupabaseClientProvider.client.auth.signOut()
        }
    }
}
