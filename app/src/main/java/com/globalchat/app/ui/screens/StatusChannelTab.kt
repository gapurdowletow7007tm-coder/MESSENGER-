package com.globalchat.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.globalchat.app.data.ChannelItem
import com.globalchat.app.data.ChannelPost
import com.globalchat.app.data.SocialRepository
import com.globalchat.app.data.StatusItem
import kotlinx.coroutines.launch

@Composable
fun StatusChannelTab(
    socialRepository: SocialRepository,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var statuses by remember { mutableStateOf<List<StatusItem>>(emptyList()) }
    var channels by remember { mutableStateOf<List<ChannelItem>>(emptyList()) }
    var viewingStatus by remember { mutableStateOf<StatusItem?>(null) }
    var activeChannel by remember { mutableStateOf<ChannelItem?>(null) }
    var showNewStatusDialog by remember { mutableStateOf(false) }
    var showNewChannelDialog by remember { mutableStateOf(false) }

    fun loadData() {
        scope.launch {
            socialRepository.getActiveStatuses().onSuccess { statuses = it }
            socialRepository.getChannels().onSuccess { channels = it }
        }
    }

    LaunchedEffect(Unit) { loadData() }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("24 Saatlik Durumlar", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = { showNewStatusDialog = true }) {
                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Durum Ekle")
                }
            }
            Spacer(Modifier.height(6.dp))
            if (statuses.isEmpty()) {
                Text("Henüz aktif durum yok.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(statuses, key = { it.id }) { status ->
                        Card(
                            modifier = Modifier.width(140.dp).clickable { viewingStatus = status },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(status.authorName, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.height(4.dp))
                                Text(status.content, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }

        item {
            HorizontalDivider()
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Kanallar", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = { showNewChannelDialog = true }) {
                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Kanal Kur")
                }
            }
        }

        if (channels.isEmpty()) {
            item {
                Text("Henüz kanal oluşturulmamış.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            items(channels, key = { it.id }) { channel ->
                Card(modifier = Modifier.fillMaxWidth().clickable { activeChannel = channel }) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Rounded.Campaign, null, tint = Color.White) }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(channel.name, fontWeight = FontWeight.Bold)
                            if (channel.description.isNotBlank()) {
                                Text(channel.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewStatusDialog) {
        var text by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewStatusDialog = false },
            title = { Text("24 Saatlik Durum Paylaş") },
            text = { OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("Ne düşünüyorsun?") }, maxLines = 4) },
            confirmButton = {
                TextButton(onClick = {
                    if (text.isNotBlank()) scope.launch {
                        socialRepository.postStatus(text).onSuccess { showNewStatusDialog = false; loadData() }
                    }
                }) { Text("Paylaş") }
            },
            dismissButton = { TextButton(onClick = { showNewStatusDialog = false }) { Text("İptal") } }
        )
    }

    if (showNewChannelDialog) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewChannelDialog = false },
            title = { Text("Yeni Kanal Oluştur") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Kanal Adı") }, singleLine = true)
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Açıklama") }, maxLines = 2)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) scope.launch {
                        socialRepository.createChannel(name, desc).onSuccess { showNewChannelDialog = false; loadData() }
                    }
                }) { Text("Oluştur") }
            },
            dismissButton = { TextButton(onClick = { showNewChannelDialog = false }) { Text("İptal") } }
        )
    }

    viewingStatus?.let { status ->
        AlertDialog(
            onDismissRequest = { viewingStatus = null },
            title = { Text(status.authorName, fontWeight = FontWeight.Bold) },
            text = { Text(status.content, style = MaterialTheme.typography.bodyLarge) },
            confirmButton = { TextButton(onClick = { viewingStatus = null }) { Text("Kapat") } }
        )
    }

    activeChannel?.let { channel ->
        ChannelFeedDialog(channel = channel, socialRepository = socialRepository, onDismiss = { activeChannel = null })
    }
}

@Composable
private fun ChannelFeedDialog(channel: ChannelItem, socialRepository: SocialRepository, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var posts by remember { mutableStateOf<List<ChannelPost>>(emptyList()) }
    var newPost by remember { mutableStateOf("") }

    fun loadPosts() { scope.launch { socialRepository.getChannelPosts(channel.id).onSuccess { posts = it } } }
    LaunchedEffect(channel.id) { loadPosts() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(channel.name, fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                LazyColumn(modifier = Modifier.heightIn(max = 240.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(posts, key = { it.id }) { post ->
                        Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                            Text(post.content, modifier = Modifier.padding(10.dp), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = newPost, onValueChange = { newPost = it }, placeholder = { Text("Duyuru yaz...") }, modifier = Modifier.weight(1f), maxLines = 2)
                    IconButton(onClick = {
                        if (newPost.isNotBlank()) {
                            val txt = newPost; newPost = ""
                            scope.launch { socialRepository.publishChannelPost(channel.id, txt).onSuccess { loadPosts() } }
                        }
                    }) { Icon(Icons.AutoMirrored.Rounded.Send, "Yayınla", tint = MaterialTheme.colorScheme.primary) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Kapat") } }
    )
}
