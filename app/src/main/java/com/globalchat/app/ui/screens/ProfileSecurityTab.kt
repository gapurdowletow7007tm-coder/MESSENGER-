package com.globalchat.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.globalchat.app.core.UiStrings
import com.globalchat.app.core.generateQrBitmap
import com.globalchat.app.core.scanQrCode
import com.globalchat.app.data.AuthRepository
import com.globalchat.app.data.ChatRepository
import com.globalchat.app.data.GroupRepository
import kotlinx.coroutines.launch

@Composable
fun ProfileSecurityTab(
    strings: UiStrings,
    currentLang: String,
    biometricEnabled: Boolean,
    authRepository: AuthRepository,
    chatRepository: ChatRepository,
    groupRepository: GroupRepository,
    onLanguageChange: (String) -> Unit,
    onBiometricToggle: (Boolean) -> Unit,
    onOpenChat: (chatId: String, title: String, isGroup: Boolean) -> Unit,
    onSignedOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val email = remember { authRepository.currentUserEmail() }
    val qrPayload = remember(email) { "globalchat:user:${email.substringBefore("@")}" }

    var showMyQr by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val languages = listOf(
        "tr" to "Türkçe",
        "tk" to "Türkmençe",
        "en" to "English",
        "ru" to "Русский"
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(56.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Rounded.Person, null, tint = MaterialTheme.colorScheme.primary) }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(strings.activeAccount, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Text(email, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.languageTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(languages) { (code, label) ->
                            FilterChip(
                                selected = currentLang == code,
                                onClick = { onLanguageChange(code) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Fingerprint, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(strings.biometricLock, fontWeight = FontWeight.SemiBold)
                        Text(strings.biometricDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = biometricEnabled, onCheckedChange = onBiometricToggle)
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { showMyQr = true }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.QrCode2, null)
                    Spacer(Modifier.width(6.dp))
                    Text(strings.myQrCode)
                }
                Button(
                    onClick = {
                        scanQrCode(
                            context = context,
                            onResult = { scanned ->
                                scope.launch {
                                    when {
                                        scanned.startsWith("globalchat:group:") -> {
                                            val code = scanned.removePrefix("globalchat:group:")
                                            groupRepository.joinByInviteCode(code)
                                                .onSuccess { res -> onOpenChat(res.chatId, res.chatName, true) }
                                                .onFailure { statusMessage = strings.qrNotFound }
                                        }
                                        else -> {
                                            val query = scanned.removePrefix("globalchat:user:").trim()
                                            chatRepository.searchUsers(query).onSuccess { users ->
                                                val match = users.firstOrNull()
                                                if (match != null) {
                                                    chatRepository.startDirectChat(match).onSuccess { id ->
                                                        onOpenChat(id, match.fullName, false)
                                                    }
                                                } else {
                                                    statusMessage = strings.qrNotFound
                                                }
                                            }.onFailure { statusMessage = strings.qrNotFound }
                                        }
                                    }
                                }
                            },
                            onError = { err -> statusMessage = err }
                        )
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.QrCodeScanner, null)
                    Spacer(Modifier.width(6.dp))
                    Text(strings.scanQr)
                }
            }
        }

        statusMessage?.let { msg ->
            item { Text(msg, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall) }
        }

        item {
            Button(
                onClick = { scope.launch { authRepository.signOut(); onSignedOut() } },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Logout, null)
                Spacer(Modifier.width(8.dp))
                Text(strings.signOut)
            }
        }
    }

    if (showMyQr) {
        val qrBitmap = remember(qrPayload) { generateQrBitmap(qrPayload) }
        AlertDialog(
            onDismissRequest = { showMyQr = false },
            title = { Text(strings.myQrCode, fontWeight = FontWeight.Bold) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    qrBitmap?.let { bmp ->
                        Image(bitmap = bmp.asImageBitmap(), contentDescription = "QR", modifier = Modifier.size(220.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(strings.qrHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = { TextButton(onClick = { showMyQr = false }) { Text(strings.close) } }
        )
    }
}
