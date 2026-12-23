package com.globalchat.app.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class StatusItem(
    val id: String,
    @SerialName("user_id") val userId: String,
    @SerialName("author_name") val authorName: String = "Kullanıcı",
    val content: String,
    @SerialName("expires_at") val expiresAt: String = "",
    @SerialName("created_at") val createdAt: String = ""
)

@Serializable
data class ChannelItem(
    val id: String,
    val name: String,
    val description: String = "",
    @SerialName("created_by") val createdBy: String,
    @SerialName("created_at") val createdAt: String = ""
)

@Serializable
data class ChannelPost(
    val id: String,
    @SerialName("channel_id") val channelId: String,
    @SerialName("author_id") val authorId: String,
    val content: String,
    @SerialName("created_at") val createdAt: String = ""
)

@Serializable
data class CallSession(
    val id: String,
    @SerialName("chat_id") val chatId: String? = null,
    @SerialName("caller_id") val callerId: String,
    @SerialName("peer_name") val peerName: String = "Sohbet",
    @SerialName("call_type") val callType: String = "audio",
    val status: String = "ringing",
    @SerialName("created_at") val createdAt: String = ""
)
