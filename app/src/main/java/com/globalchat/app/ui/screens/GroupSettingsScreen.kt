package com.globalchat.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.globalchat.app.data.ChatRepository
import com.globalchat.app.data.GroupInfo
import com.globalchat.app.data.GroupMemberUi
import com.globalchat.app.data.GroupRepository
import com.globalchat.app.data.UserProfile
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupSettingsScreen(
    chatId: String,
    groupTitle: String,
    chatRepository: ChatRepository,
    groupRepository: GroupRepository,
    onBack: () -> Unit,
    onLeftGroup: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val myId = remember { groupRepository.currentUserId().orEmpty() }

    var groupInfo by remember { mutableStateOf<GroupInfo?>(null) }
    var members by remember { mutableStateOf<List<GroupMemberUi>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var selectedMember by remember { mutableStateOf<GroupMemberUi?>(null) }

    fun loadAll() {
        scope.launch {
            isLoading = true
            groupRepository.getGroupInfo(chatId).onSuccess { groupInfo = it }
            groupRepository.getGroupMembers(chatId).onSuccess { members = it }
            isLoading = false
        }
    }

    LaunchedEffect(chatId) { loadAll() }

    val myMember = members.firstOrNull { it.userId == myId }
    val canManage = myMember?.role == "admin" || myMember?.role == "moderator"
    val isAdmin = myMember?.role == "admin"
    val isMuted = myMember?.isMuted == true

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Geri") }
                },
                title = { Text("Grup Yönetimi", fontWeight = FontWeight.Bold) },
                actions = {
                    if (canManage) {
                        IconButton(onClick = { showAddDialog = true }) {
                            Icon(Icons.Rounded.PersonAdd, "Üye Ekle")
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (isLoading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(groupInfo?.name ?: groupTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.weight(1f)) {
                                    Text("Davet Kodu", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    Text(groupInfo?.inviteCode ?: "-", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                }
                                IconButton(onClick = {
                                    val code = groupInfo?.inviteCode.orEmpty()
                                    if (code.isNotBlank()) {
                                        clipboard.setText(AnnotatedString(code))
                                        infoMessage = "Davet kodu kopyalandı: $code"
                                    }
                                }) { Icon(Icons.Rounded.ContentCopy, "Kopyala") }
                            }
                            HorizontalDivider()
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Icon(if (isMuted) Icons.Rounded.NotificationsOff else Icons.Rounded.NotificationsActive, null)
                                Spacer(Modifier.width(10.dp))
                                Text("Bildirimleri Sessize Al", modifier = Modifier.weight(1f))
                                Switch(checked = isMuted, onCheckedChange = { checked ->
                                    scope.launch {
                                        groupRepository.setMuted(chatId, checked)
                                        loadAll()
                                    }
                                })
                            }
                        }
                    }
                }

                infoMessage?.let { msg ->
                    item { Text(msg, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall) }
                }

                item {
                    Text("Üyeler (${members.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }

                items(members, key = { it.userId }) { member ->
                    val roleLabel = when (member.role) {
                        "admin" -> "Admin"
                        "moderator" -> "Moderatör"
                        else -> "Üye"
                    }
                    ListItem(
                        headlineContent = { Text(member.fullName, fontWeight = FontWeight.SemiBold) },
                        supportingContent = { Text("@${member.username} • $roleLabel") },
                        trailingContent = {
                            if (canManage && member.userId != myId) {
                                IconButton(onClick = { selectedMember = member }) {
                                    Icon(Icons.Rounded.MoreVert, "Yönet")
                                }
                            }
                        }
                    )
                    HorizontalDivider()
                }

                item {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                groupRepository.removeMember(chatId, myId).onSuccess { onLeftGroup() }
                            }
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ExitToApp, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Gruptan Ayrıl")
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddMemberDialog(
            chatRepository = chatRepository,
            existingIds = members.map { it.userId }.toSet(),
            onDismiss = { showAddDialog = false },
            onSelect = { user ->
                scope.launch {
                    groupRepository.addMember(chatId, user.id)
                        .onSuccess { showAddDialog = false; loadAll() }
                        .onFailure { infoMessage = "Üye eklenemedi: ${it.localizedMessage}" }
                }
            }
        )
    }

    selectedMember?.let { member ->
        AlertDialog(
            onDismissRequest = { selectedMember = null },
            title = { Text(member.fullName) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isAdmin) {
                        TextButton(onClick = {
                            scope.launch { groupRepository.updateMemberRole(chatId, member.userId, "admin"); selectedMember = null; loadAll() }
                        }) { Text("Admin Yap") }
                        TextButton(onClick = {
                            scope.launch { groupRepository.updateMemberRole(chatId, member.userId, "moderator"); selectedMember = null; loadAll() }
                        }) { Text("Moderatör Yap") }
                        TextButton(onClick = {
                            scope.launch { groupRepository.updateMemberRole(chatId, member.userId, "member"); selectedMember = null; loadAll() }
                        }) { Text("Standart Üye Yap") }
                    }
                    TextButton(onClick = {
                        scope.launch { groupRepository.removeMember(chatId, member.userId); selectedMember = null; loadAll() }
                    }) { Text("Gruptan Çıkar", color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = { TextButton(onClick = { selectedMember = null }) { Text("Kapat") } }
        )
    }
}

@Composable
private fun AddMemberDialog(
    chatRepository: ChatRepository,
    existingIds: Set<String>,
    onDismiss: () -> Unit,
    onSelect: (UserProfile) -> Unit
) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var users by remember { mutableStateOf<List<UserProfile>>(emptyList()) }

    LaunchedEffect(Unit) {
        chatRepository.searchUsers("").onSuccess { list -> users = list.filterNot { it.id in existingIds } }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Gruba Üye Ekle") },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = {
                        query = it
                        scope.launch {
                            chatRepository.searchUsers(it).onSuccess { list -> users = list.filterNot { u -> u.id in existingIds } }
                        }
                    },
                    placeholder = { Text("Kullanıcı ara...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 220.dp)) {
                    items(users, key = { it.id }) { user ->
                        ListItem(
                            headlineContent = { Text(user.fullName) },
                            supportingContent = { Text("@${user.username}") },
                            modifier = Modifier.clickable { onSelect(user) }
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Kapat") } }
    )
}
