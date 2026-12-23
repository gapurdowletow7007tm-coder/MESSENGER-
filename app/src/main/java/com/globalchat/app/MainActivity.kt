package com.globalchat.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.*
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.globalchat.app.core.SupabaseClientProvider
import com.globalchat.app.data.AuthRepository
import com.globalchat.app.data.ChatRepository
import com.globalchat.app.ui.screens.AuthScreen
import com.globalchat.app.ui.screens.ChatDetailScreen
import com.globalchat.app.ui.screens.HomeScreen
import com.globalchat.app.ui.theme.GlobalChatTheme
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.handleDeeplinks
import io.github.jan.supabase.auth.status.SessionStatus

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleAuthIntent(intent)
        val authRepository = AuthRepository()
        val chatRepository = ChatRepository()

        setContent {
            val systemDark = isSystemInDarkTheme()
            var isDarkTheme by remember { mutableStateOf(systemDark) }

            GlobalChatTheme(darkTheme = isDarkTheme) {
                val navController = rememberNavController()
                val startDestination = if (authRepository.isLoggedIn()) "home" else "auth"

                if (SupabaseClientProvider.isConfigured) {
                    val sessionStatus by SupabaseClientProvider.client.auth.sessionStatus
                        .collectAsState(initial = SessionStatus.Initializing)

                    LaunchedEffect(sessionStatus) {
                        if (sessionStatus is SessionStatus.Authenticated) {
                            navController.navigate("home") {
                                popUpTo("auth") { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = startDestination
                ) {
                    composable("auth") {
                        AuthScreen(
                            authRepository = authRepository,
                            onAuthSuccess = {
                                navController.navigate("home") {
                                    popUpTo("auth") { inclusive = true }
                                }
                            }
                        )
                    }

                    composable("home") {
                        HomeScreen(
                            authRepository = authRepository,
                            chatRepository = chatRepository,
                            isDarkTheme = isDarkTheme,
                            onToggleTheme = { isDarkTheme = !isDarkTheme },
                            onOpenChat = { chatId, title, isGroup ->
                                val safeTitle = Uri.encode(title)
                                navController.navigate("chat/$chatId/$safeTitle/$isGroup")
                            },
                            onSignedOut = {
                                navController.navigate("auth") {
                                    popUpTo("home") { inclusive = true }
                                }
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
                            onBack = { navController.popBackStack() }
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
}
