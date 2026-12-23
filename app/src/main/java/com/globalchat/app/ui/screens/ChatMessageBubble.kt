package com.globalchat.app.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.globalchat.app.data.MessageItem

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatMessageBubble(
    msg: MessageItem,
    isMine: Boolean,
    isPlayingAudio: Boolean,
    onLongClick: () -> Unit,
    onImageClick: (String) -> Unit,
    onFileClick: (String) -> Unit,
    onAudioToggle: () -> Unit
) {
    val metaColor = if (isMine) Color.White.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant
    val pinTint = if (isMine) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.primary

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
                .background(if (isMine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                .combinedClickable(onClick = {}, onLongClick = onLongClick)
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
                    MessageMediaContent(
                        msg = msg,
                        isMine = isMine,
                        metaColor = metaColor,
                        isPlayingAudio = isPlayingAudio,
                        onImageClick = onImageClick,
                        onFileClick = onFileClick,
                        onAudioToggle = onAudioToggle
                    )
                }

                Row(
                    modifier = Modifier.align(Alignment.End).padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (msg.isPinned && !msg.deletedForEveryone) {
                        Icon(Icons.Rounded.PushPin, null, modifier = Modifier.size(12.dp), tint = pinTint)
                    }
                    if (msg.isEdited && !msg.deletedForEveryone) {
                        Text("Düzenlendi", style = MaterialTheme.typography.labelSmall, color = metaColor)
                    }
                    Text(msg.createdAt.takeLast(14).take(5), style = MaterialTheme.typography.labelSmall, color = metaColor)
                }
            }
        }

        if (msg.reactions.isNotBlank() && !msg.deletedForEveryone) {
            Surface(shape = RoundedCornerShape(12.dp), tonalElevation = 2.dp, modifier = Modifier.padding(top = 2.dp)) {
                Text(msg.reactions, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
            }
        }
    }
}

@Composable
private fun MessageMediaContent(
    msg: MessageItem,
    isMine: Boolean,
    metaColor: Color,
    isPlayingAudio: Boolean,
    onImageClick: (String) -> Unit,
    onFileClick: (String) -> Unit,
    onAudioToggle: () -> Unit
) {
    val textColor = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface
    val iconTint = if (isMine) Color.White else MaterialTheme.colorScheme.primary
    val url = msg.mediaUrl

    when {
        msg.mediaType == "image" && !url.isNullOrBlank() -> {
            AsyncImage(
                model = url,
                contentDescription = "Fotoğraf",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onImageClick(url) }
            )
            Spacer(Modifier.height(4.dp))
        }

        msg.mediaType == "file" && !url.isNullOrBlank() -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black.copy(alpha = 0.12f))
                    .clickable { onFileClick(url) }
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Description, null, tint = iconTint)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(msg.mediaName ?: "Belge", color = textColor, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("Açmak için dokun", style = MaterialTheme.typography.labelSmall, color = metaColor)
                }
            }
            Spacer(Modifier.height(4.dp))
        }

        msg.mediaType == "audio" && !url.isNullOrBlank() -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black.copy(alpha = 0.12f))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onAudioToggle, modifier = Modifier.size(36.dp)) {
                    Icon(if (isPlayingAudio) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, "Oynat", tint = iconTint)
                }
                Spacer(Modifier.width(6.dp))
                Text(if (isPlayingAudio) "Oynatılıyor..." else "Sesli Mesaj", color = textColor, fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.height(4.dp))
        }

        else -> Text(msg.content, color = textColor)
    }
}

@Composable
fun FullScreenImageDialog(url: String, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(16.dp), color = Color.Black) {
            AsyncImage(
                model = url,
                contentDescription = "Büyük Fotoğraf",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp).clickable { onDismiss() }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatMessageActionsSheet(
    msg: MessageItem,
    isMine: Boolean,
    onDismiss: () -> Unit,
    onReaction: (String) -> Unit,
    onReply: () -> Unit,
    onCopy: () -> Unit,
    onTogglePin: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                listOf("👍", "❤️", "😂", "😮", "🙏", "🔥").forEach { emoji ->
                    TextButton(onClick = { onReaction(emoji) }) {
                        Text(emoji, style = MaterialTheme.typography.headlineSmall)
                    }
                }
            }
            HorizontalDivider()
            if (!msg.deletedForEveryone) {
                ListItem(headlineContent = { Text("Yanıtla") }, leadingContent = { Icon(Icons.Rounded.Reply, null) }, modifier = Modifier.clickable { onReply() })
                if (msg.mediaType == "text") {
                    ListItem(headlineContent = { Text("Kopyala") }, leadingContent = { Icon(Icons.Rounded.ContentCopy, null) }, modifier = Modifier.clickable { onCopy() })
                }
                ListItem(
                    headlineContent = { Text(if (msg.isPinned) "Sabitlemeyi Kaldır" else "Sabitle") },
                    leadingContent = { Icon(Icons.Rounded.PushPin, null) },
                    modifier = Modifier.clickable { onTogglePin() }
                )
                if (isMine && msg.mediaType == "text") {
                    ListItem(headlineContent = { Text("Düzenle") }, leadingContent = { Icon(Icons.Rounded.Edit, null) }, modifier = Modifier.clickable { onEdit() })
                }
                if (isMine) {
                    ListItem(
                        headlineContent = { Text("Herkesten Sil", color = MaterialTheme.colorScheme.error) },
                        leadingContent = { Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error) },
                        modifier = Modifier.clickable { onDelete() }
                    )
                }
            }
        }
    }
}
