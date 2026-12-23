package com.globalchat.app.data

import com.globalchat.app.core.SupabaseClientProvider
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
data class GroupInfo(
    val id: String,
    val name: String? = null,
    @SerialName("invite_code") val inviteCode: String? = null
)

@Serializable
data class GroupMemberRow(
    @SerialName("chat_id") val chatId: String,
    @SerialName("user_id") val userId: String,
    val role: String = "member",
    @SerialName("is_muted") val isMuted: Boolean = false
)

@Serializable
data class JoinGroupResult(
    @SerialName("chat_id") val chatId: String,
    @SerialName("chat_name") val chatName: String
)

data class GroupMemberUi(
    val userId: String,
    val fullName: String,
    val username: String,
    val role: String,
    val isMuted: Boolean
)

class GroupRepository {

    private val client get() = SupabaseClientProvider.client

    fun currentUserId(): String? = runCatching {
        client.auth.currentUserOrNull()?.id
    }.getOrNull()

    suspend fun getGroupInfo(chatId: String): Result<GroupInfo> = runCatching {
        client.postgrest["chats"]
            .select { filter { eq("id", chatId) } }
            .decodeSingle<GroupInfo>()
    }

    suspend fun getGroupMembers(chatId: String): Result<List<GroupMemberUi>> = runCatching {
        val rows = client.postgrest["chat_members"]
            .select { filter { eq("chat_id", chatId) } }
            .decodeList<GroupMemberRow>()
        if (rows.isEmpty()) return@runCatching emptyList()

        val profiles = client.postgrest["profiles"]
            .select { filter { isIn("id", rows.map { it.userId }) } }
            .decodeList<UserProfile>()
            .associateBy { it.id }

        rows.map { row ->
            val p = profiles[row.userId]
            GroupMemberUi(
                userId = row.userId,
                fullName = p?.fullName ?: "Kullanıcı",
                username = p?.username ?: "",
                role = row.role,
                isMuted = row.isMuted
            )
        }.sortedBy {
            when (it.role) {
                "admin" -> 0
                "moderator" -> 1
                else -> 2
            }
        }
    }

    suspend fun addMember(chatId: String, userId: String): Result<Unit> = runCatching {
        client.postgrest["chat_members"].insert(
            buildJsonObject {
                put("chat_id", chatId)
                put("user_id", userId)
                put("role", "member")
            }
        )
    }

    suspend fun updateMemberRole(chatId: String, userId: String, role: String): Result<Unit> = runCatching {
        client.postgrest["chat_members"].update({ set("role", role) }) {
            filter {
                eq("chat_id", chatId)
                eq("user_id", userId)
            }
        }
    }

    suspend fun removeMember(chatId: String, userId: String): Result<Unit> = runCatching {
        client.postgrest["chat_members"].delete {
            filter {
                eq("chat_id", chatId)
                eq("user_id", userId)
            }
        }
    }

    suspend fun setMuted(chatId: String, muted: Boolean): Result<Unit> = runCatching {
        val myId = currentUserId() ?: error("Oturum bulunamadı")
        client.postgrest["chat_members"].update({ set("is_muted", muted) }) {
            filter {
                eq("chat_id", chatId)
                eq("user_id", myId)
            }
        }
    }

    suspend fun joinByInviteCode(code: String): Result<JoinGroupResult> = runCatching {
        client.postgrest.rpc(
            function = "join_group_by_code",
            parameters = buildJsonObject { put("p_code", code.trim()) }
        ).decodeSingle<JoinGroupResult>()
    }

    suspend fun saveFcmToken(token: String): Result<Unit> = runCatching {
        if (!SupabaseClientProvider.isConfigured) return@runCatching
        val myId = currentUserId() ?: return@runCatching
        client.postgrest["device_tokens"].upsert(
            buildJsonObject {
                put("user_id", myId)
                put("token", token)
                put("platform", "android")
            }
        ) {
            onConflict = "token"
        }
    }
}
