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
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.globalchat.app.data.AuthRepository
import com.globalchat.app.data.ChatListItem
import com.globalchat.app.data.ChatRepository
import com.globalchat.app.data.UserProfile
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    authRepository: AuthRepository,
    chatRepository: ChatRepository,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onOpenChat: (chatId: String, title: String, isGroup: Boolean) -> Unit,
    onSignedOut: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("Tümü") }

    var chats by remember { mutableStateOf<List<ChatListItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorText by remember { mutableStateOf<String?>(null) }

    var showNewChatDialog by remember { mutableStateOf(false) }
    var showNewGroupDialog by remember { mutableStateOf(false) }

    fun loadChats() {
        scope.launch {
            isLoading = true
            errorText = null
            chatRepository.getUserChats()
                .onSuccess { chats = it }
                .onFailure { errorText = it.localizedMessage }
            isLoading = false
        }
    }

    LaunchedEffect(Unit) { loadChats() }

    val filteredChats = remember(chats, searchQuery, selectedFilter) {
        chats.filter { item ->
            val filterOk = when (selectedFilter) {
                "Gruplar" -> item.isGroup
                "Sabitlenenler" -> item.isPinned
                else -> true
            }
            filterOk && (searchQuery.isBlank() || item.title.contains(searchQuery, ignoreCase = true))
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = when (selectedTab) {
                            0 -> "GLOBAL CHAT"
                            1 -> "Durum & Kanallar"
                            2 -> "Aramalar"
                            else -> "Profil"
                        },
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                },
                actions = {
                    if (selectedTab == 0) {
                        IconButton(onClick = { showNewChatDialog = true }) {
                            Icon(Icons.Rounded.PersonSearch, contentDescription = "Kişi Ara")
                        }
                        IconButton(onClick = { showNewGroupDialog = true }) {
                            Icon(Icons.Rounded.GroupAdd, contentDescription = "Yeni Grup")
                        }
                        IconButton(onClick = { loadChats() }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Yenile")
                        }
                    }
                    IconButton(onClick = onToggleTheme) {
                        Icon(if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode, contentDescription = "Tema")
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                val tabs = listOf(
                    Triple("Sohbetler", Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline),
                    Triple("Durum", Icons.Rounded.DonutLarge, Icons.Outlined.DonutLarge),
                    Triple("Aramalar", Icons.Rounded.Call, Icons.Outlined.Call),
                    Triple("Profil", Icons.Rounded.Person, Icons.Outlined.Person)
                )
                tabs.forEachIndexed { index, (label, selectedIcon, unselectedIcon) ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Icon(if (selectedTab == index) selectedIcon else unselectedIcon, contentDescription = label) },
                        label = { Text(label) }
                    )
                }
            }
        }
    ) { padding ->
        when (selectedTab) {
            0 -> Column(modifier = Modifier.fillMaxSize().padding(padding)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Sohbet veya grup ara...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
                )

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(listOf("Tümü", "Gruplar", "Sabitlenenler")) { filter ->
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { selectedFilter = filter },
                            label = { Text(filter) }
                        )
                    }
                }

                when {
                    isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                    errorText != null -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text("Yükleme hatası: $errorText", color = MaterialTheme.colorScheme.error)
                    }
                    filteredChats.isEmpty() -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Rounded.Forum, null, modifier = Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(12.dp))
                            Text("Henüz sohbet yok.", fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Sağ üstten kişi arayarak birebir sohbet başlatabilir veya yeni grup kurabilirsiniz.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(filteredChats, key = { it.chatId }) { chat ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenChat(chat.chatId, chat.title, chat.isGroup) }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (chat.isGroup) Icons.Rounded.Groups else Icons.Rounded.Person,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(chat.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = if (chat.isGroup) "Grup Sohbeti" else "Birebir Sohbet",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (chat.isPinned) {
                                    Icon(Icons.Rounded.PushPin, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }

            3 -> Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier.size(56.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Person, null, tint = MaterialTheme.colorScheme.primary)
                        }
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text("Aktif Hesap", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Text(authRepository.currentUserEmail(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Button(
                    onClick = {
                        scope.launch {
                            authRepository.signOut()
                            onSignedOut()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Logout, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Çıkış Yap")
                }
            }

            else -> Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text(
                    text = if (selectedTab == 1) "24 saatlik Durumlar ve Kanallar sonraki adımda eklenecek."
                    else "WebRTC Sesli ve Görüntülü Aramalar sonraki adımda eklenecek.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showNewChatDialog) {
        SearchUserDialog(
            chatRepository = chatRepository,
            onDismiss = { showNewChatDialog = false },
            onUserSelected = { profile ->
                scope.launch {
                    chatRepository.startDirectChat(profile).onSuccess { chatId ->
                        showNewChatDialog = false
                        loadChats()
                        onOpenChat(chatId, profile.fullName, false)
                    }
                }
            }
        )
    }

    if (showNewGroupDialog) {
        var groupName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewGroupDialog = false },
            title = { Text("Yeni Grup Oluştur") },
            text = {
                OutlinedTextField(
                    value = groupName,
                    onValueChange = { groupName = it },
                    label = { Text("Grup Adı") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (groupName.isNotBlank()) {
                            scope.launch {
                                chatRepository.createGroup(groupName).onSuccess { chatId ->
                                    showNewGroupDialog = false
                                    loadChats()
                                    onOpenChat(chatId, groupName.trim(), true)
                                }
                            }
                        }
                    }
                ) { Text("Oluştur") }
            },
            dismissButton = {
                TextButton(onClick = { showNewGroupDialog = false }) { Text("İptal") }
            }
        )
    }
}

@Composable
private fun SearchUserDialog(
    chatRepository: ChatRepository,
    onDismiss: () -> Unit,
    onUserSelected: (UserProfile) -> Unit
) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<UserProfile>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        searching = true
        chatRepository.searchUsers("").onSuccess { results = it }
        searching = false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kişi Ara") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = {
                        query = it
                        scope.launch {
                            searching = true
                            chatRepository.searchUsers(it).onSuccess { list -> results = list }
                            searching = false
                        }
                    },
                    placeholder = { Text("Ad veya @kullanıcı adı...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                if (searching) {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                } else if (results.isEmpty()) {
                    Text("Kullanıcı bulunamadı.", style = MaterialTheme.typography.bodySmall)
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 240.dp)) {
                        items(results, key = { it.id }) { user ->
                            ListItem(
                                headlineContent = { Text(user.fullName, fontWeight = FontWeight.SemiBold) },
                                supportingContent = { Text("@${user.username}") },
                                modifier = Modifier.clickable { onUserSelected(user) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Kapat") }
        }
    )
}
