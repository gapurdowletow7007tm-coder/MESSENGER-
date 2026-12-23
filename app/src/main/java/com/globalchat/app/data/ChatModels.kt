package com.globalchat.app.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class UserProfile(
    val id: String,
    @SerialName("full_name") val fullName: String = "Kullanıcı",
    val username: String = "",
    val email: String? = null
)

@Serializable
data class ChatRoom(
    val id: String,
    val name: String? = null,
    @SerialName("is_group") val isGroup: Boolean = false,
    @SerialName("created_by") val createdBy: String? = null,
    @SerialName("updated_at") val updatedAt: String = ""
)

@Serializable
data class ChatMember(
    @SerialName("chat_id") val chatId: String,
    @SerialName("user_id") val userId: String,
    val role: String = "member",
    @SerialName("is_pinned") val isPinned: Boolean = false
)

@Serializable
data class MessageItem(
    val id: String,
    @SerialName("chat_id") val chatId: String,
    @SerialName("sender_id") val senderId: String,
    val content: String,
    @SerialName("media_type") val mediaType: String = "text",
    @SerialName("media_url") val mediaUrl: String? = null,
    @SerialName("media_name") val mediaName: String? = null,
    @SerialName("reply_to_text") val replyToText: String? = null,
    @SerialName("is_edited") val isEdited: Boolean = false,
    @SerialName("deleted_for_everyone") val deletedForEveryone: Boolean = false,
    @SerialName("is_pinned") val isPinned: Boolean = false,
    val reactions: String = "",
    @SerialName("created_at") val createdAt: String = ""
)

data class ChatListItem(
    val chatId: String,
    val title: String,
    val isGroup: Boolean,
    val isPinned: Boolean
)
