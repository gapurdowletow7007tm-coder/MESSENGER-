package com.globalchat.app.core

import android.content.Context
import com.globalchat.app.data.ChatListItem
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
private data class CachedChat(
    val chatId: String,
    val title: String,
    val isGroup: Boolean,
    val isPinned: Boolean
)

class AppPreferences(context: Context) {

    private val prefs = context.getSharedPreferences("global_chat_prefs", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    fun getLanguage(): String = prefs.getString("app_lang", "tr") ?: "tr"

    fun setLanguage(code: String) {
        prefs.edit().putString("app_lang", code).apply()
    }

    fun isBiometricEnabled(): Boolean = prefs.getBoolean("biometric_lock", false)

    fun setBiometricEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("biometric_lock", enabled).apply()
    }

    fun saveCachedChats(chats: List<ChatListItem>) {
        runCatching {
            val mapped = chats.map { CachedChat(it.chatId, it.title, it.isGroup, it.isPinned) }
            prefs.edit().putString("cached_chats", json.encodeToString(mapped)).apply()
        }
    }

    fun loadCachedChats(): List<ChatListItem> {
        return runCatching {
            val raw = prefs.getString("cached_chats", null) ?: return emptyList()
            json.decodeFromString<List<CachedChat>>(raw).map {
                ChatListItem(it.chatId, it.title, it.isGroup, it.isPinned)
            }
        }.getOrDefault(emptyList())
    }
}
