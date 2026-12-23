package com.globalchat.app.data

import com.globalchat.app.core.SupabaseClientProvider
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.RealtimeChannel
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class ChatRepository {

    private val client get() = SupabaseClientProvider.client

    fun currentUserId(): String? = runCatching {
        client.auth.currentUserOrNull()?.id
    }.getOrNull()

    private fun requireUid(): String =
        currentUserId() ?: error("Oturum bulunamadı. Lütfen tekrar giriş yapın.")

    suspend fun searchUsers(query: String): Result<List<UserProfile>> = runCatching {
        val myId = requireUid()
        val q = query.trim()
        val list = client.postgrest["profiles"].select {
            if (q.isNotEmpty()) {
                filter {
                    or {
                        ilike("username", "%$q%")
                        ilike("full_name", "%$q%")
                    }
                }
            }
            limit(25)
        }.decodeList<UserProfile>()
        list.filterNot { it.id == myId }
    }

    suspend fun getUserChats(): Result<List<ChatListItem>> = runCatching {
        val myId = requireUid()
        val memberships = client.postgrest["chat_members"]
            .select { filter { eq("user_id", myId) } }
            .decodeList<ChatMember>()

        if (memberships.isEmpty()) return@runCatching emptyList()

        val chatIds = memberships.map { it.chatId }
        val rooms = client.postgrest["chats"]
            .select {
                filter { isIn("id", chatIds) }
                order("updated_at", Order.DESCENDING)
            }
            .decodeList<ChatRoom>()

        val memberByChat = memberships.associateBy { it.chatId }
        rooms.map { room ->
            val m = memberByChat[room.id]
            ChatListItem(
                chatId = room.id,
                title = room.name?.takeIf { it.isNotBlank() } ?: "Sohbet",
                isGroup = room.isGroup,
                isPinned = m?.isPinned ?: false
            )
        }.sortedByDescending { it.isPinned }
    }

    suspend fun startDirectChat(target: UserProfile): Result<String> = runCatching {
        val myId = requireUid()
        val created = client.postgrest["chats"].insert(
            buildJsonObject {
                put("name", target.fullName)
                put("is_group", false)
                put("created_by", myId)
            }
        ) { select() }.decodeSingle<ChatRoom>()

        client.postgrest["chat_members"].insert(
            listOf(
                buildJsonObject { put("chat_id", created.id); put("user_id", myId); put("role", "member") },
                buildJsonObject { put("chat_id", created.id); put("user_id", target.id); put("role", "member") }
            )
        )
        created.id
    }

    suspend fun createGroup(name: String): Result<String> = runCatching {
        val myId = requireUid()
        val created = client.postgrest["chats"].insert(
            buildJsonObject {
                put("name", name.trim())
                put("is_group", true)
                put("created_by", myId)
            }
        ) { select() }.decodeSingle<ChatRoom>()

        client.postgrest["chat_members"].insert(
            buildJsonObject {
                put("chat_id", created.id)
                put("user_id", myId)
                put("role", "admin")
            }
        )
        created.id
    }

    suspend fun getMessages(chatId: String): Result<List<MessageItem>> = runCatching {
        client.postgrest["messages"]
            .select {
                filter { eq("chat_id", chatId) }
                order("created_at", Order.ASCENDING)
            }
            .decodeList<MessageItem>()
    }

    suspend fun sendMessage(
        chatId: String,
        content: String,
        replyToText: String? = null
    ): Result<MessageItem> = runCatching {
        val myId = requireUid()
        client.postgrest["messages"].insert(
            buildJsonObject {
                put("chat_id", chatId)
                put("sender_id", myId)
                put("content", content.trim())
                put("media_type", "text")
                if (!replyToText.isNullOrBlank()) {
                    put("reply_to_text", replyToText.take(120))
                }
            }
        ) { select() }.decodeSingle<MessageItem>()
    }

    suspend fun uploadAndSendMedia(
        chatId: String,
        mediaType: String,
        fileName: String,
        bytes: ByteArray,
        caption: String = ""
    ): Result<MessageItem> = runCatching {
        val myId = requireUid()
        val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_").takeLast(60)
        val storagePath = "$chatId/${System.currentTimeMillis()}_$safeName"

        val bucket = client.storage.from("chat-media")
        bucket.upload(storagePath, bytes) { upsert = true }
        val publicUrl = bucket.publicUrl(storagePath)

        val defaultLabel = when (mediaType) {
            "image" -> "Fotoğraf"
            "audio" -> "Sesli mesaj"
            else -> fileName
        }

        client.postgrest["messages"].insert(
            buildJsonObject {
                put("chat_id", chatId)
                put("sender_id", myId)
                put("content", caption.ifBlank { defaultLabel })
                put("media_type", mediaType)
                put("media_url", publicUrl)
                put("media_name", fileName)
            }
        ) { select() }.decodeSingle<MessageItem>()
    }

    suspend fun editMessage(messageId: String, newContent: String): Result<Unit> = runCatching {
        client.postgrest["messages"].update({
            set("content", newContent.trim())
            set("is_edited", true)
        }) {
            filter { eq("id", messageId) }
        }
    }

    suspend fun deleteMessageForEveryone(messageId: String): Result<Unit> = runCatching {
        client.postgrest["messages"].update({
            set("deleted_for_everyone", true)
            set("content", "Bu mesaj silindi")
        }) {
            filter { eq("id", messageId) }
        }
    }

    suspend fun togglePinMessage(messageId: String, currentlyPinned: Boolean): Result<Unit> = runCatching {
        client.postgrest["messages"].update({
            set("is_pinned", !currentlyPinned)
        }) {
            filter { eq("id", messageId) }
        }
    }

    suspend fun toggleReaction(messageId: String, currentReactions: String, emoji: String): Result<Unit> = runCatching {
        val list = currentReactions.split(" ").filter { it.isNotBlank() }.toMutableList()
        if (list.contains(emoji)) list.remove(emoji) else list.add(emoji)
        client.postgrest["messages"].update({
            set("reactions", list.joinToString(" "))
        }) {
            filter { eq("id", messageId) }
        }
    }

    fun openMessagesChannel(chatId: String): Pair<RealtimeChannel, Flow<PostgresAction>> {
        val channel = client.realtime.channel("chat-messages-$chatId")
        val flow = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
            table = "messages"
        }
        return channel to flow
    }
}
