package com.globalchat.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.globalchat.app.data.AuthRepository
import kotlinx.coroutines.launch

private enum class AuthStep { LOGIN, REGISTER, VERIFY, RESET }

@Composable
fun AuthScreen(
    authRepository: AuthRepository,
    onAuthSuccess: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var step by remember { mutableStateOf(AuthStep.LOGIN) }

    var fullName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    var isLoading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Rounded.Forum,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(64.dp)
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "GLOBAL CHAT",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = when (step) {
                    AuthStep.LOGIN -> "Hesabına güvenli giriş yap"
                    AuthStep.REGISTER -> "Ücretsiz hesap oluştur"
                    AuthStep.VERIFY -> "E-posta doğrulaması bekleniyor"
                    AuthStep.RESET -> "Şifre sıfırlama bağlantısı al"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(24.dp))

            if (step == AuthStep.REGISTER) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Ad ve Soyad") },
                    leadingIcon = { Icon(Icons.Rounded.Person, null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it.lowercase().filter { c -> c.isLetterOrDigit() || c == '_' } },
                    label = { Text("Kullanıcı Adı") },
                    prefix = { Text("@") },
                    leadingIcon = { Icon(Icons.Rounded.AlternateEmail, null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
            }

            if (step != AuthStep.VERIFY) {
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("E-posta (Gmail vb.)") },
                    leadingIcon = { Icon(Icons.Rounded.Email, null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (step == AuthStep.LOGIN || step == AuthStep.REGISTER) {
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Şifre") },
                    leadingIcon = { Icon(Icons.Rounded.Lock, null) },
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, null)
                        }
                    },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (step == AuthStep.VERIFY) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "$email adresine doğrulama bağlantısı gönderildi. E-postanı onayladıktan sonra giriş yapabilirsin.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }

            message?.let {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = it,
                    color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Spacer(Modifier.height(20.dp))

            Button(
                onClick = {
                    scope.launch {
                        isLoading = true
                        message = null
                        isError = false
                        when (step) {
                            AuthStep.LOGIN -> authRepository.signIn(email, password)
                                .onSuccess { onAuthSuccess() }
                                .onFailure { isError = true; message = it.localizedMessage ?: "Giriş başarısız." }

                            AuthStep.REGISTER -> authRepository.signUp(email, password, fullName, username)
                                .onSuccess {
                                    if (authRepository.isLoggedIn()) {
                                        onAuthSuccess()
                                    } else {
                                        step = AuthStep.VERIFY
                                        message = "Doğrulama e-postası gönderildi."
                                    }
                                }
                                .onFailure { isError = true; message = it.localizedMessage ?: "Kayıt başarısız." }

                            AuthStep.VERIFY -> authRepository.resendVerification(email)
                                .onSuccess { message = "Doğrulama bağlantısı tekrar gönderildi." }
                                .onFailure { isError = true; message = it.localizedMessage ?: "Gönderilemedi." }

                            AuthStep.RESET -> authRepository.sendPasswordReset(email)
                                .onSuccess { message = "Şifre sıfırlama bağlantısı e-postana gönderildi." }
                                .onFailure { isError = true; message = it.localizedMessage ?: "Gönderilemedi." }
                        }
                        isLoading = false
                    }
                },
                enabled = !isLoading,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Text(
                        text = when (step) {
                            AuthStep.LOGIN -> "Giriş Yap"
                            AuthStep.REGISTER -> "Kayıt Ol"
                            AuthStep.VERIFY -> "E-postayı Tekrar Gönder"
                            AuthStep.RESET -> "Sıfırlama Bağlantısı Gönder"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (step == AuthStep.LOGIN || step == AuthStep.REGISTER) {
                Spacer(Modifier.height(14.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f))
                    Text(
                        text = "  veya  ",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider(modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(14.dp))

                OutlinedButton(
                    onClick = {
                        scope.launch {
                            isLoading = true
                            message = null
                            isError = false
                            authRepository.signInWithGoogle()
                                .onFailure {
                                    isError = true
                                    message = it.localizedMessage ?: "Google ile giriş başlatılamadı."
                                }
                            isLoading = false
                        }
                    },
                    enabled = !isLoading,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Icon(Icons.Rounded.AccountCircle, contentDescription = null)
                    Spacer(Modifier.width(10.dp))
                    Text("Google ile Devam Et", fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(Modifier.height(12.dp))

            when (step) {
                AuthStep.LOGIN -> {
                    TextButton(onClick = { step = AuthStep.RESET; message = null }) { Text("Şifremi Unuttum") }
                    TextButton(onClick = { step = AuthStep.REGISTER; message = null }) { Text("Hesabın yok mu? Kayıt Ol") }
                }
                else -> {
                    TextButton(onClick = { step = AuthStep.LOGIN; message = null }) { Text("Giriş Ekranına Dön") }
                }
            }
        }
    }
}
