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
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.Instant

class SocialRepository {

    private val client get() = SupabaseClientProvider.client

    fun currentUserId(): String? = runCatching {
        client.auth.currentUserOrNull()?.id
    }.getOrNull()

    private fun requireUid(): String =
        currentUserId() ?: error("Oturum bulunamadı.")

    suspend fun getActiveStatuses(): Result<List<StatusItem>> = runCatching {
        client.postgrest["statuses"]
            .select {
                filter { gt("expires_at", Instant.now().toString()) }
                order("created_at", Order.DESCENDING)
            }
            .decodeList<StatusItem>()
    }

    suspend fun postStatus(content: String): Result<StatusItem> = runCatching {
        val myId = requireUid()
        val emailName = client.auth.currentUserOrNull()?.email?.substringBefore("@") ?: "Üye"
        client.postgrest["statuses"].insert(
            buildJsonObject {
                put("user_id", myId)
                put("author_name", emailName)
                put("content", content.trim())
            }
        ) { select() }.decodeSingle<StatusItem>()
    }

    suspend fun getChannels(): Result<List<ChannelItem>> = runCatching {
        client.postgrest["channels"]
            .select { order("created_at", Order.DESCENDING) }
            .decodeList<ChannelItem>()
    }

    suspend fun createChannel(name: String, description: String): Result<ChannelItem> = runCatching {
        val myId = requireUid()
        client.postgrest["channels"].insert(
            buildJsonObject {
                put("name", name.trim())
                put("description", description.trim())
                put("created_by", myId)
            }
        ) { select() }.decodeSingle<ChannelItem>()
    }

    suspend fun getChannelPosts(channelId: String): Result<List<ChannelPost>> = runCatching {
        client.postgrest["channel_posts"]
            .select {
                filter { eq("channel_id", channelId) }
                order("created_at", Order.DESCENDING)
            }
            .decodeList<ChannelPost>()
    }

    suspend fun publishChannelPost(channelId: String, content: String): Result<ChannelPost> = runCatching {
        val myId = requireUid()
        client.postgrest["channel_posts"].insert(
            buildJsonObject {
                put("channel_id", channelId)
                put("author_id", myId)
                put("content", content.trim())
            }
        ) { select() }.decodeSingle<ChannelPost>()
    }

    suspend fun getCallHistory(): Result<List<CallSession>> = runCatching {
        client.postgrest["calls"]
            .select {
                order("created_at", Order.DESCENDING)
                limit(30)
            }
            .decodeList<CallSession>()
    }

    suspend fun startCall(chatId: String?, peerName: String, callType: String): Result<CallSession> = runCatching {
        val myId = requireUid()
        client.postgrest["calls"].insert(
            buildJsonObject {
                if (!chatId.isNullOrBlank()) put("chat_id", chatId)
                put("caller_id", myId)
                put("peer_name", peerName)
                put("call_type", callType)
                put("status", "ringing")
            }
        ) { select() }.decodeSingle<CallSession>()
    }

    suspend fun updateCallStatus(callId: String, status: String): Result<Unit> = runCatching {
        client.postgrest["calls"].update({ set("status", status) }) {
            filter { eq("id", callId) }
        }
    }

    fun openCallsChannel(): Pair<RealtimeChannel, Flow<PostgresAction>> {
        val channel = client.realtime.channel("global-calls")
        val flow = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
            table = "calls"
        }
        return channel to flow
    }
}
