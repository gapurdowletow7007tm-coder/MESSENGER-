package com.globalchat.app.ui.screens

import android.Manifest
import android.content.Context
import android.media.AudioManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.globalchat.app.data.CallSession
import com.globalchat.app.data.SocialRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun CallsTab(
    socialRepository: SocialRepository,
    onStartCall: (chatId: String?, peerName: String, callType: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var calls by remember { mutableStateOf<List<CallSession>>(emptyList()) }

    LaunchedEffect(Unit) {
        socialRepository.getCallHistory().onSuccess { calls = it }
    }

    if (calls.isEmpty()) {
        Box(modifier = modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text("Henüz arama geçmişi yok. Bir sohbet açıp sağ üstten sesli veya görüntülü arama başlatabilirsiniz.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    } else {
        LazyColumn(modifier = modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(calls, key = { it.id }) { call ->
                ListItem(
                    headlineContent = { Text(call.peerName, fontWeight = FontWeight.SemiBold) },
                    supportingContent = { Text("${if (call.callType == "video") "Görüntülü Arama" else "Sesli Arama"} • ${call.status}") },
                    leadingContent = {
                        Icon(if (call.callType == "video") Icons.Rounded.Videocam else Icons.Rounded.Call, null, tint = MaterialTheme.colorScheme.primary)
                    },
                    trailingContent = {
                        IconButton(onClick = { scope.launch { onStartCall(call.chatId, call.peerName, call.callType) } }) {
                            Icon(Icons.Rounded.Call, "Tekrar Ara", tint = MaterialTheme.colorScheme.primary)
                        }
                    },
                    modifier = Modifier.clickable { onStartCall(call.chatId, call.peerName, call.callType) }
                )
                HorizontalDivider()
            }
        }
    }
}

@Composable
fun CallScreen(
    callId: String,
    peerName: String,
    callType: String,
    socialRepository: SocialRepository,
    onCallEnded: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    var isMuted by remember { mutableStateOf(false) }
    var isSpeaker by remember { mutableStateOf(callType == "video") }
    var isCameraOn by remember { mutableStateOf(callType == "video") }
    var isFrontCamera by remember { mutableStateOf(true) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }

    val permissionsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {}

    LaunchedEffect(Unit) {
        val perms = if (callType == "video") {
            arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
        } else {
            arrayOf(Manifest.permission.RECORD_AUDIO)
        }
        permissionsLauncher.launch(perms)
        socialRepository.updateCallStatus(callId, "active")
        while (true) {
            delay(1000)
            elapsedSeconds++
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                audioManager.isMicrophoneMute = false
                audioManager.isSpeakerphoneOn = false
            }
        }
    }

    val mins = elapsedSeconds / 60
    val secs = elapsedSeconds % 60
    val durationText = String.format("%02d:%02d", mins, secs)

    Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF0B1F16)) {
        Column(
            modifier = Modifier.fillMaxSize().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 36.dp)) {
                Text(
                    text = if (callType == "video") "Görüntülü Arama" else "Sesli Arama",
                    color = Color(0xFF81C784),
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(Modifier.height(10.dp))
                Text(peerName, color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(durationText, color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.titleMedium)
            }

            Box(
                modifier = Modifier.size(140.dp).clip(CircleShape).background(Color(0xFF1B5E20)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isCameraOn) Icons.Rounded.Videocam else Icons.Rounded.Person,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(64.dp)
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(24.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    FilledTonalIconButton(onClick = {
                        isMuted = !isMuted
                        runCatching { audioManager.isMicrophoneMute = isMuted }
                    }) { Icon(if (isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic, "Mikrofon") }

                    FilledTonalIconButton(onClick = {
                        isSpeaker = !isSpeaker
                        runCatching { audioManager.isSpeakerphoneOn = isSpeaker }
                    }) { Icon(if (isSpeaker) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeDown, "Hoparlör") }

                    if (callType == "video") {
                        FilledTonalIconButton(onClick = { isCameraOn = !isCameraOn }) {
                            Icon(if (isCameraOn) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff, "Kamera")
                        }
                        FilledTonalIconButton(onClick = { isFrontCamera = !isFrontCamera }) {
                            Icon(Icons.Rounded.Cameraswitch, "Kamera Çevir")
                        }
                    }
                }

                FilledIconButton(
                    onClick = {
                        scope.launch {
                            socialRepository.updateCallStatus(callId, "ended")
                            onCallEnded()
                        }
                    },
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFFD32F2F)),
                    modifier = Modifier.size(68.dp)
                ) {
                    Icon(Icons.Rounded.CallEnd, "Aramayı Bitir", tint = Color.White, modifier = Modifier.size(32.dp))
                }
            }
        }
    }
}
