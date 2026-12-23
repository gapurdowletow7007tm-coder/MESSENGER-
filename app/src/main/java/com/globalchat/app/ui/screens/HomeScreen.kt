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
import com.globalchat.app.core.AppPreferences
import com.globalchat.app.core.UiStrings
import com.globalchat.app.data.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    strings: UiStrings,
    currentLang: String,
    biometricEnabled: Boolean,
    prefs: AppPreferences,
    authRepository: AuthRepository,
    chatRepository: ChatRepository,
    groupRepository: GroupRepository,
    socialRepository: SocialRepository,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onLanguageChange: (String) -> Unit,
    onBiometricToggle: (Boolean) -> Unit,
    onOpenChat: (chatId: String, title: String, isGroup: Boolean) -> Unit,
    onStartCall: (chatId: String?, peerName: String, callType: String) -> Unit,
    onSignedOut: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilterIndex by remember { mutableIntStateOf(0) }

    var chats by remember { mutableStateOf(prefs.loadCachedChats()) }
    var isLoading by remember { mutableStateOf(chats.isEmpty()) }
    var isOffline by remember { mutableStateOf(false) }

    var showNewChatDialog by remember { mutableStateOf(false) }
    var showNewGroupDialog by remember { mutableStateOf(false) }
    var showJoinCodeDialog by remember { mutableStateOf(false) }

    fun loadChats() {
        scope.launch {
            isLoading = chats.isEmpty()
            chatRepository.getUserChats()
                .onSuccess {
                    chats = it
                    isOffline = false
                    prefs.saveCachedChats(it)
                }
                .onFailure {
                    chats = prefs.loadCachedChats()
                    isOffline = true
                }
            isLoading = false
        }
    }

    LaunchedEffect(Unit) { loadChats() }

    val filteredChats = remember(chats, searchQuery, selectedFilterIndex) {
        chats.filter { item ->
            val filterOk = when (selectedFilterIndex) {
                1 -> item.isGroup
                2 -> item.isPinned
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
                            1 -> strings.statusTab
                            2 -> strings.callsTab
                            else -> strings.profileTab
                        },
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                },
                actions = {
                    if (selectedTab == 0) {
                        IconButton(onClick = { showNewChatDialog = true }) { Icon(Icons.Rounded.PersonSearch, "Kişi Ara") }
                        IconButton(onClick = { showNewGroupDialog = true }) { Icon(Icons.Rounded.GroupAdd, "Yeni Grup") }
                        IconButton(onClick = { showJoinCodeDialog = true }) { Icon(Icons.Rounded.Link, "Kodla Katıl") }
                        IconButton(onClick = { loadChats() }) { Icon(Icons.Rounded.Refresh, "Yenile") }
                    }
                    IconButton(onClick = onToggleTheme) {
                        Icon(if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode, "Tema")
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                val tabs = listOf(
                    Triple(strings.chatsTab, Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline),
                    Triple(strings.statusTab, Icons.Rounded.DonutLarge, Icons.Outlined.DonutLarge),
                    Triple(strings.callsTab, Icons.Rounded.Call, Icons.Outlined.Call),
                    Triple(strings.profileTab, Icons.Rounded.Person, Icons.Outlined.Person)
                )
                tabs.forEachIndexed { index, (label, selectedIcon, unselectedIcon) ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Icon(if (selectedTab == index) selectedIcon else unselectedIcon, label) },
                        label = { Text(label) }
                    )
                }
            }
        }
    ) { padding ->
        when (selectedTab) {
            0 -> Column(modifier = Modifier.fillMaxSize().padding(padding)) {
                if (isOffline) {
                    Surface(color = MaterialTheme.colorScheme.tertiaryContainer, modifier = Modifier.fillMaxWidth()) {
                        Text(strings.offlineBanner, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                    }
                }
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(strings.searchHint) },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
                )
                val filterLabels = listOf(strings.filterAll, strings.filterGroups, strings.filterPinned)
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filterLabels.indices.toList()) { idx ->
                        FilterChip(selected = selectedFilterIndex == idx, onClick = { selectedFilterIndex = idx }, label = { Text(filterLabels[idx]) })
                    }
                }
                when {
                    isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    filteredChats.isEmpty() -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(strings.noChats, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(filteredChats, key = { it.chatId }) { chat ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable { onOpenChat(chat.chatId, chat.title, chat.isGroup) }.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier.size(50.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) { Icon(if (chat.isGroup) Icons.Rounded.Groups else Icons.Rounded.Person, null, tint = MaterialTheme.colorScheme.primary) }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(chat.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(if (chat.isGroup) strings.groupChat else strings.directChat, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (chat.isPinned) Icon(Icons.Rounded.PushPin, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }

            1 -> StatusChannelTab(socialRepository = socialRepository, modifier = Modifier.padding(padding))
            2 -> CallsTab(socialRepository = socialRepository, onStartCall = onStartCall, modifier = Modifier.padding(padding))
            else -> ProfileSecurityTab(
                strings = strings,
                currentLang = currentLang,
                biometricEnabled = biometricEnabled,
                authRepository = authRepository,
                chatRepository = chatRepository,
                groupRepository = groupRepository,
                onLanguageChange = onLanguageChange,
                onBiometricToggle = onBiometricToggle,
                onOpenChat = onOpenChat,
                onSignedOut = onSignedOut,
                modifier = Modifier.padding(padding)
            )
        }
    }

    if (showNewChatDialog) {
        SearchUserDialog(chatRepository = chatRepository, onDismiss = { showNewChatDialog = false }) { profile ->
            scope.launch {
                chatRepository.startDirectChat(profile).onSuccess { chatId ->
                    showNewChatDialog = false; loadChats(); onOpenChat(chatId, profile.fullName, false)
                }
            }
        }
    }

    if (showNewGroupDialog) {
        var groupName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewGroupDialog = false },
            title = { Text("Yeni Grup") },
            text = { OutlinedTextField(value = groupName, onValueChange = { groupName = it }, label = { Text("Grup Adı") }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    if (groupName.isNotBlank()) scope.launch {
                        chatRepository.createGroup(groupName).onSuccess { id ->
                            showNewGroupDialog = false; loadChats(); onOpenChat(id, groupName.trim(), true)
                        }
                    }
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showNewGroupDialog = false }) { Text(strings.close) } }
        )
    }

    if (showJoinCodeDialog) {
        var code by remember { mutableStateOf("") }
        var joinError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showJoinCodeDialog = false },
            title = { Text("Davet Kodu") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Kod") }, singleLine = true)
                    joinError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (code.isNotBlank()) scope.launch {
                        groupRepository.joinByInviteCode(code)
                            .onSuccess { res -> showJoinCodeDialog = false; loadChats(); onOpenChat(res.chatId, res.chatName, true) }
                            .onFailure { joinError = strings.qrNotFound }
                    }
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showJoinCodeDialog = false }) { Text(strings.close) } }
        )
    }
}

@Composable
private fun SearchUserDialog(chatRepository: ChatRepository, onDismiss: () -> Unit, onUserSelected: (UserProfile) -> Unit) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<UserProfile>>(emptyList()) }
    LaunchedEffect(Unit) { chatRepository.searchUsers("").onSuccess { results = it } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kişi Ara") },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { q -> query = q; scope.launch { chatRepository.searchUsers(q).onSuccess { results = it } } },
                    placeholder = { Text("@username...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 220.dp)) {
                    items(results, key = { it.id }) { user ->
                        ListItem(
                            headlineContent = { Text(user.fullName) },
                            supportingContent = { Text("@${user.username}") },
                            modifier = Modifier.clickable { onUserSelected(user) }
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } }
    )
}
