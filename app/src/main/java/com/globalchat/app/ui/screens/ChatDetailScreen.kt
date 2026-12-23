package com.globalchat.app.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.globalchat.app.core.VoiceAudioHelper
import com.globalchat.app.core.readUriPayload
import com.globalchat.app.data.ChatRepository
import com.globalchat.app.data.MessageItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatDetailScreen(
    chatId: String,
    chatTitle: String,
    isGroup: Boolean,
    chatRepository: ChatRepository,
    onBack: () -> Unit,
    onOpenGroupSettings: () -> Unit = {},
    onStartCall: (callType: String) -> Unit = {}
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

    DisposableEffect(Unit) { onDispose { voiceHelper.release() } }

    fun refreshMessages() {
        scope.launch {
            chatRepository.getMessages(chatId).onSuccess { list ->
                messages = list
                if (list.isNotEmpty()) listState.animateScrollToItem(list.lastIndex)
            }
        }
    }

    fun uploadUri(uri: Uri, mediaType: String, fallbackName: String) {
        scope.launch {
            isUploading = true
            statusError = null
            val payload = withContext(Dispatchers.IO) { readUriPayload(context, uri, fallbackName) }
            if (payload == null) {
                statusError = "Dosya okunamadı veya 15 MB sınırını aşıyor."
            } else {
                chatRepository.uploadAndSendMedia(chatId, mediaType, payload.first, payload.second)
                    .onSuccess { refreshMessages() }
                    .onFailure { statusError = "Yükleme hatası: ${it.localizedMessage}" }
            }
            isUploading = false
        }
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) uploadUri(uri, "image", "photo.jpg")
    }
    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) uploadUri(uri, "file", "belge.pdf")
    }
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) isRecording = voiceHelper.startRecording()
        else statusError = "Sesli mesaj için mikrofon izni gereklidir."
    }

    LaunchedEffect(chatId) {
        refreshMessages()
        val (channel, changeFlow) = chatRepository.openMessagesChannel(chatId)
        val collectJob = launch { changeFlow.collect { refreshMessages() } }
        runCatching { channel.subscribe() }
        try { collectJob.join() } finally { runCatching { channel.unsubscribe() } }
    }

    val pinnedMessage = remember(messages) { messages.lastOrNull { it.isPinned && !it.deletedForEveryone } }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Geri") }
                },
                title = {
                    Column {
                        Text(chatTitle, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (isGroup) "Grup Sohbeti" else "Çevrimiçi", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                },
                actions = {
                    IconButton(onClick = { onStartCall("audio") }) { Icon(Icons.Rounded.Call, "Sesli Arama") }
                    IconButton(onClick = { onStartCall("video") }) { Icon(Icons.Rounded.Videocam, "Görüntülü Arama") }
                    if (isGroup) {
                        IconButton(onClick = onOpenGroupSettings) { Icon(Icons.Rounded.Settings, "Grup Yönetimi") }
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (isUploading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())

            statusError?.let { err ->
                Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.weight(1f))
                        IconButton(onClick = { statusError = null }) { Icon(Icons.Rounded.Close, "Kapat", modifier = Modifier.size(16.dp)) }
                    }
                }
            }

            pinnedMessage?.let { pinned ->
                Surface(color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.PushPin, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(pinned.content, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    }
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    ChatMessageBubble(
                        msg = msg,
                        isMine = msg.senderId == currentUserId,
                        isPlayingAudio = playingMessageId == msg.id,
                        onLongClick = { selectedMessage = msg },
                        onImageClick = { fullScreenImageUrl = it },
                        onFileClick = { url -> runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } },
                        onAudioToggle = {
                            if (playingMessageId == msg.id) {
                                voiceHelper.stopPlayback()
                                playingMessageId = null
                            } else if (!msg.mediaUrl.isNullOrBlank()) {
                                playingMessageId = msg.id
                                voiceHelper.playUrl(msg.mediaUrl) { playingMessageId = null }
                            }
                        }
                    )
                }
            }

            if (replyTarget != null || editTarget != null) {
                Surface(color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (editTarget != null) "Mesajı Düzenle" else "Yanıtlanıyor", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            Text((editTarget ?: replyTarget)?.content.orEmpty(), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { replyTarget = null; editTarget = null; inputText = "" }) { Icon(Icons.Rounded.Close, "İptal") }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    IconButton(onClick = { showAttachMenu = true }, enabled = !isUploading && !isRecording) {
                        Icon(Icons.Rounded.AttachFile, "Medya Ekle")
                    }
                    DropdownMenu(expanded = showAttachMenu, onDismissRequest = { showAttachMenu = false }) {
                        DropdownMenuItem(text = { Text("Fotoğraf Gönder") }, leadingIcon = { Icon(Icons.Rounded.Image, null) }, onClick = { showAttachMenu = false; imagePicker.launch("image/*") })
                        DropdownMenuItem(text = { Text("PDF / Belge Gönder") }, leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, null) }, onClick = { showAttachMenu = false; pdfPicker.launch("application/pdf") })
                    }
                }

                OutlinedTextField(
                    value = if (isRecording) "Ses kaydediliyor... Durdurup gönderin" else inputText,
                    onValueChange = { if (!isRecording) inputText = it },
                    enabled = !isRecording,
                    placeholder = { Text("Mesaj yaz...") },
                    shape = RoundedCornerShape(24.dp),
                    maxLines = 4,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(6.dp))

                if (inputText.isNotBlank() && !isRecording) {
                    FilledIconButton(
                        onClick = {
                            val text = inputText.trim()
                            val currentEdit = editTarget
                            val currentReply = replyTarget
                            inputText = ""; editTarget = null; replyTarget = null
                            scope.launch {
                                if (currentEdit != null) chatRepository.editMessage(currentEdit.id, text)
                                else chatRepository.sendMessage(chatId, text, currentReply?.content)
                                refreshMessages()
                            }
                        },
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) { Icon(Icons.AutoMirrored.Rounded.Send, "Gönder", tint = Color.White) }
                } else {
                    FilledIconButton(
                        onClick = {
                            if (isRecording) {
                                isRecording = false
                                val file = voiceHelper.stopRecording()
                                if (file != null) {
                                    scope.launch {
                                        isUploading = true
                                        val bytes = withContext(Dispatchers.IO) { file.readBytes() }
                                        chatRepository.uploadAndSendMedia(chatId, "audio", file.name, bytes)
                                            .onSuccess { refreshMessages() }
                                            .onFailure { statusError = "Ses gönderilemedi: ${it.localizedMessage}" }
                                        file.delete()
                                        isUploading = false
                                    }
                                }
                            } else {
                                val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                if (ok) isRecording = voiceHelper.startRecording()
                                else micPermission.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = if (isRecording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                    ) { Icon(if (isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic, "Sesli Mesaj", tint = Color.White) }
                }
            }
        }
    }

    fullScreenImageUrl?.let { url -> FullScreenImageDialog(url = url, onDismiss = { fullScreenImageUrl = null }) }

    selectedMessage?.let { msg ->
        ChatMessageActionsSheet(
            msg = msg,
            isMine = msg.senderId == currentUserId,
            onDismiss = { selectedMessage = null },
            onReaction = { emoji ->
                selectedMessage = null
                scope.launch { chatRepository.toggleReaction(msg.id, msg.reactions, emoji); refreshMessages() }
            },
            onReply = { replyTarget = msg; editTarget = null; selectedMessage = null },
            onCopy = { clipboard.setText(AnnotatedString(msg.content)); selectedMessage = null },
            onTogglePin = {
                selectedMessage = null
                scope.launch { chatRepository.togglePinMessage(msg.id, msg.isPinned); refreshMessages() }
            },
            onEdit = { editTarget = msg; replyTarget = null; inputText = msg.content; selectedMessage = null },
            onDelete = {
                selectedMessage = null
                scope.launch { chatRepository.deleteMessageForEveryone(msg.id); refreshMessages() }
            }
        )
    }
}
