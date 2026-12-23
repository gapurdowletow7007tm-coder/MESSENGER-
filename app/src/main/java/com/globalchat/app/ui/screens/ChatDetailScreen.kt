package com.globalchat.app.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.globalchat.app.core.VoiceAudioHelper
import com.globalchat.app.core.readUriPayload
import com.globalchat.app.data.ChatRepository
import com.globalchat.app.data.MessageItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatDetailScreen(
    chatId: String,
    chatTitle: String,
    isGroup: Boolean,
    chatRepository: ChatRepository,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()
    val currentUserId = remember { chatRepository.currentUserId().orEmpty() }
    val voiceHelper = remember { VoiceAudioHelper(context) }

    var messages by remember { mutableStateOf<List<MessageItem>>(emptyList()) }
    var inputText by remember { mutableStateOf("") }
    var replyTarget by remember { mutableStateOf<MessageItem?>(null) }
    var editTarget by remember { mutableStateOf<MessageItem?>(null) }
    var selectedMessage by remember { mutableStateOf<MessageItem?>(null) }
    var fullScreenImageUrl by remember { mutableStateOf<String?>(null) }

    var showAttachMenu by remember { mutableStateOf(false) }
    var isUploading by remember { mutableStateOf(false) }
    var isRecording by remember { mutableStateOf(false) }
    var playingMessageId by remember { mutableStateOf<String?>(null) }
    var statusError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose { voiceHelper.release() }
    }

    fun refreshMessages() {
        scope.launch {
            chatRepository.getMessages(chatId).onSuccess { list ->
                messages = list
                if (list.isNotEmpty()) {
                    listState.animateScrollToItem(list.lastIndex)
                }
            }
        }
    }

    fun uploadSelectedUri(uri: Uri, mediaType: String, fallbackName: String) {
        scope.launch {
            isUploading = true
            statusError = null
            val payload = withContext(Dispatchers.IO) {
                readUriPayload(context, uri, fallbackName)
            }
            if (payload == null) {
                statusError = "Dosya okunamadı veya 15 MB sınırını aşıyor."
            } else {
                chatRepository.uploadAndSendMedia(
                    chatId = chatId,
                    mediaType = mediaType,
                    fileName = payload.first,
                    bytes = payload.second
                ).onSuccess {
                    refreshMessages()
                }.onFailure {
                    statusError = "Yükleme hatası: ${it.localizedMessage}"
                }
            }
            isUploading = false
        }
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) uploadSelectedUri(uri, "image", "photo.jpg")
    }

    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) uploadSelectedUri(uri, "file", "belge.pdf")
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            isRecording = voiceHelper.startRecording()
        } else {
            statusError = "Sesli mesaj için mikrofon izni gereklidir."
        }
    }

    LaunchedEffect(chatId) {
        refreshMessages()
        val (channel, changeFlow) = chatRepository.openMessagesChannel(chatId)
        val collectJob = launch {
            changeFlow.collect { refreshMessages() }
        }
        runCatching { channel.subscribe() }
        try {
            collectJob.join()
        } finally {
            runCatching { channel.unsubscribe() }
        }
    }

    val pinnedMessage = remember(messages) {
        messages.lastOrNull { it.isPinned && !it.deletedForEveryone }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Geri")
                    }
                },
                title = {
                    Column {
                        Text(
                            text = chatTitle,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isGroup) "Grup Sohbeti" else "Çevrimiçi",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (isUploading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            statusError?.let { err ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { statusError = null }) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Kapat",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            pinnedMessage?.let { pinned ->
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.PushPin,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = pinned.content,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    val isMine = msg.senderId == currentUserId
                    val metaColor = if (isMine) {
                        Color.White.copy(alpha = 0.75f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    val pinTint = if (isMine) {
                        Color.White.copy(alpha = 0.8f)
                    } else {
                        MaterialTheme.colorScheme.primary
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
                    ) {
                        Box(
                            modifier = Modifier
                                .widthIn(max = 290.dp)
                                .clip(
                                    RoundedCornerShape(
                                        topStart = 16.dp,
                                        topEnd = 16.dp,
                                        bottomStart = if (isMine) 16.dp else 4.dp,
                                        bottomEnd = if (isMine) 4.dp else 16.dp
                                    )
                                )
                                .background(
                                    if (isMine) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .combinedClickable(
                                    onClick = {},
                                    onLongClick = { selectedMessage = msg }
                                )
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Column {
                                if (!msg.replyToText.isNullOrBlank() && !msg.deletedForEveryone) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color.Black.copy(alpha = 0.12f))
                                            .padding(6.dp)
                                    ) {
                                        Text(
                                            text = msg.replyToText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isMine) Color.White.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                }

                                if (msg.deletedForEveryone) {
                                    Text(
                                        text = "Bu mesaj silindi",
                                        color = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface,
                                        fontStyle = FontStyle.Italic
                                    )
                                } else {
                                    when (msg.mediaType) {
                                        "image" -> if (!msg.mediaUrl.isNullOrBlank()) {
                                            AsyncImage(
                                                model = msg.mediaUrl,
                                                contentDescription = "Fotoğraf",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(210.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable { fullScreenImageUrl = msg.mediaUrl }
                                            )
                                            Spacer(Modifier.height(4.dp))
                                        }

                                        "file" -> if (!msg.mediaUrl.isNullOrBlank()) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(Color.Black.copy(alpha = 0.12f))
                                                    .clickable {
                                                        runCatching {
                                                            context.startActivity(
                                                                Intent(Intent.ACTION_VIEW, Uri.parse(msg.mediaUrl))
                                                            )
                                                        }
                                                    }
                                                    .padding(10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Description,
                                                    contentDescription = null,
                                                    tint = if (isMine) Color.White else MaterialTheme.colorScheme.primary
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Column(Modifier.weight(1f)) {
                                                    Text(
                                                        text = msg.mediaName ?: "Belge",
                                                        color = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "Açmak için dokun",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = metaColor
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.height(4.dp))
                                        }

                                        "audio" -> if (!msg.mediaUrl.isNullOrBlank()) {
                                            val isPlaying = playingMessageId == msg.id
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(Color.Black.copy(alpha = 0.12f))
                                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                IconButton(
                                                    onClick = {
                                                        if (isPlaying) {
                                                            voiceHelper.stopPlayback()
                                                            playingMessageId = null
                                                        } else {
                                                            playingMessageId = msg.id
                                                            voiceHelper.playUrl(msg.mediaUrl) {
                                                                playingMessageId = null
                                                            }
                                                        }
                                                    },
                                                    modifier = Modifier.size(36.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                                        contentDescription = "Oynat",
                                                        tint = if (isMine) Color.White else MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    text = if (isPlaying) "Oynatılıyor..." else "Sesli Mesaj",
                                                    color = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Medium
                                                )
                                            }
                                            Spacer(Modifier.height(4.dp
