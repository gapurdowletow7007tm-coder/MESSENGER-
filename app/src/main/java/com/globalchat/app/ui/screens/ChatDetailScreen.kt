package com.globalchat.app.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.globalchat.app.data.ChatRepository
import com.globalchat.app.data.MessageItem
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatDetailScreen(
    chatId: String,
    chatTitle: String,
    isGroup: Boolean,
    chatRepository: ChatRepository,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()
    val currentUserId = remember { chatRepository.currentUserId().orEmpty() }

    var messages by remember { mutableStateOf<List<MessageItem>>(emptyList()) }
    var inputText by remember { mutableStateOf("") }
    var replyTarget by remember { mutableStateOf<MessageItem?>(null) }
    var editTarget by remember { mutableStateOf<MessageItem?>(null) }
    var selectedMessage by remember { mutableStateOf<MessageItem?>(null) }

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

    // İlk yükleme + Gerçek zamanlı dinleme (Realtime)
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

    val pinnedMessage = remember(messages) { messages.lastOrNull { it.isPinned && !it.deletedForEveryone } }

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
                        Text(chatTitle, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            // Sabitlenen Mesaj Bandı
            pinnedMessage?.let { pinned ->
                Surface(color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.PushPin, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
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

            // Mesaj Listesi
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    val isMine = msg.senderId == currentUserId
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

                                Text(
                                    text = if (msg.deletedForEveryone) "Bu mesaj silindi" else msg.content,
                                    color = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface,
                                    fontStyle = if (msg.deletedForEveryone) FontStyle.Italic else FontStyle.Normal
                                )

                                Row(
                                    modifier = Modifier.align(Alignment.End).padding(top = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (msg.isPinned && !msg.deletedForEveryone) {
                                        Icon(
                                            Icons.Rounded.PushPin,
                                            null,
                                            modifier = Modifier.size(12.dp),
                                            tint = if (isMine) Color.White.copy(0.8f) else MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    if (msg.isEdited && !msg.deletedForEveryone) {
                                        Text(
                                            text = "Düzenlendi",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isMine) Color.White.copy(0.75f) else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = msg.createdAt.takeLast(14).take(5),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isMine) Color.White.copy(0.75f) else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        if (msg.reactions.isNotBlank() && !msg.deletedForEveryone) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                tonalElevation = 2.dp,
                                modifier = Modifier.padding(top = 2.dp)
                            ) {
                                Text(
                                    text = msg.reactions,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Yanıtlama veya Düzenleme Önizleme Çubuğu
            if (replyTarget != null || editTarget != null) {
                Surface(color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = if (editTarget != null) "Mesajı Düzenle" else "Yanıtlanıyor",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = (editTarget ?: replyTarget)?.content.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { replyTarget = null; editTarget = null; inputText = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "İptal")
                        }
                    }
                }
            }

            // Mesaj Giriş Çubuğu
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("Mesaj yaz...") },
                    shape = RoundedCornerShape(24.dp),
                    maxLines = 4,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                FilledIconButton(
                    onClick = {
                        val text = inputText.trim()
                        if (text.isBlank()) return@FilledIconButton
                        val currentEdit = editTarget
                        val currentReply = replyTarget
                        inputText = ""
                        editTarget = null
                        replyTarget = null

                        scope.launch {
                            if (currentEdit != null) {
                                chatRepository.editMessage(currentEdit.id, text)
                            } else {
                                chatRepository.sendMessage(chatId, text, currentReply?.content)
                            }
                            refreshMessages()
                        }
                    },
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Gönder", tint = Color.White)
                }
            }
        }
    }

    // Uzun Basma Menüsü (Bottom Sheet)
    selectedMessage?.let { msg ->
        val isMine = msg.senderId == currentUserId
        ModalBottomSheet(onDismissRequest = { selectedMessage = null }) {
            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                // Hızlı Emoji Tepkileri
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    listOf("👍", "❤️", "😂", "😮", "🙏", "🔥").forEach { emoji ->
                        TextButton(onClick = {
                            selectedMessage = null
                            scope.launch {
                                chatRepository.toggleReaction(msg.id, msg.reactions, emoji)
                                refreshMessages()
                            }
                        }) { Text(emoji, style = MaterialTheme.typography.headlineSmall) }
                    }
                }
                HorizontalDivider()

                if (!msg.deletedForEveryone) {
                    ListItem(
                        headlineContent = { Text("Yanıtla") },
                        leadingContent = { Icon(Icons.Rounded.Reply, null) },
                        modifier = Modifier.combinedClickable(onClick = {
                            replyTarget = msg
                            editTarget = null
                            selectedMessage = null
                        })
                    )
                    ListItem(
                        headlineContent = { Text("Kopyala") },
                        leadingContent = { Icon(Icons.Rounded.ContentCopy, null) },
                        modifier = Modifier.combinedClickable(onClick = {
                            clipboard.setText(AnnotatedString(msg.content))
                            selectedMessage = null
                        })
                    )
                    ListItem(
                        headlineContent = { Text(if (msg.isPinned) "Sabitlemeyi Kaldır" else "Sabitle") },
                        leadingContent = { Icon(Icons.Rounded.PushPin, null) },
                        modifier = Modifier.combinedClickable(onClick = {
                            selectedMessage = null
                            scope.launch {
                                chatRepository.togglePinMessage(msg.id, msg.isPinned)
                                refreshMessages()
                            }
                        })
                    )
                    if (isMine) {
                        ListItem(
                            headlineContent = { Text("Düzenle") },
                            leadingContent = { Icon(Icons.Rounded.Edit, null) },
                            modifier = Modifier.combinedClickable(onClick = {
                                editTarget = msg
                                replyTarget = null
                                inputText = msg.content
                                selectedMessage = null
                            })
                        )
                        ListItem(
                            headlineContent = { Text("Herkesten Sil", color = MaterialTheme.colorScheme.error) },
                            leadingContent = { Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error) },
                            modifier = Modifier.combinedClickable(onClick = {
                                selectedMessage = null
                                scope.launch {
                                    chatRepository.deleteMessageForEveryone(msg.id)
                                    refreshMessages()
                                }
                            })
                        )
                    }
                }
            }
        }
    }
}
