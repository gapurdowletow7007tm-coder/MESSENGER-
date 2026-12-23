package com.globalchat.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.globalchat.app.core.*
import com.globalchat.app.data.*
import com.globalchat.app.ui.screens.*
import com.globalchat.app.ui.theme.GlobalChatTheme
import com.google.firebase.messaging.FirebaseMessaging
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.handleDeeplinks
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleAuthIntent(intent)
        requestNotificationPermissionIfNeeded()

        val prefs = AppPreferences(this)
        val authRepository = AuthRepository()
        val chatRepository = ChatRepository()
        val groupRepository = GroupRepository()
        val socialRepository = SocialRepository()

        setContent {
            val scope = rememberCoroutineScope()
            val systemDark = isSystemInDarkTheme()
            var isDarkTheme by remember { mutableStateOf(systemDark) }
            var langCode by remember { mutableStateOf(prefs.getLanguage()) }
            var biometricEnabled by remember { mutableStateOf(prefs.isBiometricEnabled()) }
            var isUnlocked by remember { mutableStateOf(!biometricEnabled) }
            var lockError by remember { mutableStateOf<String?>(null) }

            val strings = remember(langCode) { getUiStrings(langCode) }

            GlobalChatTheme(darkTheme = isDarkTheme) {
                if (!isUnlocked) {
                    LaunchedEffect(Unit) {
                        authenticateBiometric(
                            activity = this@MainActivity,
                            title = strings.unlockTitle,
                            subtitle = strings.biometricDesc,
                            onSuccess = { isUnlocked = true },
                            onError = { lockError = it }
                        )
                    }
                    Surface(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Rounded.Lock, null, modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(16.dp))
                            Text(strings.unlockTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            lockError?.let {
                                Spacer(Modifier.height(8.dp))
                                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            }
                            Spacer(Modifier.height(24.dp))
                            Button(onClick = {
                                authenticateBiometric(
                                    activity = this@MainActivity,
                                    title = strings.unlockTitle,
                                    subtitle = strings.biometricDesc,
                                    onSuccess = { isUnlocked = true },
                                    onError = { lockError = it }
                                )
                            }) { Text(strings.unlockButton) }
                        }
                    }
                    return@GlobalChatTheme
                }

                val navController = rememberNavController()
                val startDestination = if (authRepository.isLoggedIn()) "home" else "auth"

                fun initiateCall(chatId: String?, peerName: String, callType: String) {
                    scope.launch {
                        socialRepository.startCall(chatId, peerName, callType).onSuccess { session ->
                            navController.navigate("call/${session.id}/${Uri.encode(peerName)}/$callType")
                        }
                    }
                }

                if (SupabaseClientProvider.isConfigured) {
                    val sessionStatus by SupabaseClientProvider.client.auth.sessionStatus
                        .collectAsState(initial = SessionStatus.Initializing)

                    LaunchedEffect(sessionStatus) {
                        if (sessionStatus is SessionStatus.Authenticated) {
                            runCatching {
                                FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                                    scope.launch { groupRepository.saveFcmToken(token) }
                                }
                            }
                            navController.navigate("home") {
                                popUpTo("auth") { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    }
                }

                NavHost(navController = navController, startDestination = startDestination) {
                    composable("auth") {
                        AuthScreen(
                            authRepository = authRepository,
                            onAuthSuccess = {
                                navController.navigate("home") { popUpTo("auth") { inclusive = true } }
                            }
                        )
                    }

                    composable("home") {
                        HomeScreen(
                            strings = strings,
                            currentLang = langCode,
                            biometricEnabled = biometricEnabled,
                            prefs = prefs,
                            authRepository = authRepository,
                            chatRepository = chatRepository,
                            groupRepository = groupRepository,
                            socialRepository = socialRepository,
                            isDarkTheme = isDarkTheme,
                            onToggleTheme = { isDarkTheme = !isDarkTheme },
                            onLanguageChange = { code ->
                                langCode = code
                                prefs.setLanguage(code)
                            },
                            onBiometricToggle = { enabled ->
                                biometricEnabled = enabled
                                prefs.setBiometricEnabled(enabled)
                            },
                            onOpenChat = { chatId, title, isGroup ->
                                navController.navigate("chat/$chatId/${Uri.encode(title)}/$isGroup")
                            },
                            onStartCall = { chatId, peerName, callType ->
                                initiateCall(chatId, peerName, callType)
                            },
                            onSignedOut = {
                                navController.navigate("auth") { popUpTo("home") { inclusive = true } }
                            }
                        )
                    }

                    composable("chat/{chatId}/{title}/{isGroup}") { entry ->
                        val chatId = entry.arguments?.getString("chatId").orEmpty()
                        val title = Uri.decode(entry.arguments?.getString("title").orEmpty())
                        val isGroup = entry.arguments?.getString("isGroup") == "true"

                        ChatDetailScreen(
                            chatId = chatId,
                            chatTitle = title,
                            isGroup = isGroup,
                            chatRepository = chatRepository,
                            onBack = { navController.popBackStack() },
                            onOpenGroupSettings = {
                                navController.navigate("group_settings/$chatId/${Uri.encode(title)}")
                            },
                            onStartCall = { callType -> initiateCall(chatId, title, callType) }
                        )
                    }

                    composable("group_settings/{chatId}/{title}") { entry ->
                        val chatId = entry.arguments?.getString("chatId").orEmpty()
                        val title = Uri.decode(entry.arguments?.getString("title").orEmpty())

                        GroupSettingsScreen(
                            chatId = chatId,
                            groupTitle = title,
                            chatRepository = chatRepository,
                            groupRepository = groupRepository,
                            onBack = { navController.popBackStack() },
                            onLeftGroup = {
                                navController.navigate("home") { popUpTo("home") { inclusive = true } }
                            }
                        )
                    }

                    composable("call/{callId}/{peerName}/{callType}") { entry ->
                        val callId = entry.arguments?.getString("callId").orEmpty()
                        val peerName = Uri.decode(entry.arguments?.getString("peerName").orEmpty())
                        val callType = entry.arguments?.getString("callType") ?: "audio"

                        CallScreen(
                            callId = callId,
                            peerName = peerName,
                            callType = callType,
                            socialRepository = socialRepository,
                            onCallEnded = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleAuthIntent(intent)
    }

    private fun handleAuthIntent(intent: Intent?) {
        if (intent != null && SupabaseClientProvider.isConfigured) {
            runCatching { SupabaseClientProvider.client.handleDeeplinks(intent) }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
            }
        }
    }
}
