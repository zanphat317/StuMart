package com.example.stumart.data.repository

import android.util.Log
import com.example.stumart.data.supabase.Conversation
import com.example.stumart.data.supabase.Message
import com.example.stumart.data.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.RealtimeChannel
import io.github.jan.supabase.realtime.decodeRecord
import io.github.jan.supabase.realtime.postgresChangeFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.format.DateTimeFormatter

object ChatRepository {
    private val _conversations = MutableStateFlow<List<Conversation>>(emptyList())
    val conversations: StateFlow<List<Conversation>> = _conversations.asStateFlow()

    private val _currentMessages = MutableStateFlow<List<Message>>(emptyList())
    val currentMessages: StateFlow<List<Message>> = _currentMessages.asStateFlow()

    suspend fun getOrCreateConversation(postId: Long, buyerId: String, sellerId: String): Result<Conversation> {
        return try {
            val existing = SupabaseClient.client.postgrest["conversations"]
                .select {
                    filter {
                        eq("post_id", postId)
                        eq("buyer_id", buyerId)
                        eq("seller_id", sellerId)
                    }
                }
                .decodeSingleOrNull<Conversation>()

            if (existing != null) {
                Result.success(existing)
            } else {
                val newConv = Conversation(
                    postId = postId,
                    buyerId = buyerId,
                    sellerId = sellerId,
                    lastMessage = "Bắt đầu cuộc trò chuyện",
                    updatedAt = getCurrentIsoTimestamp()
                )
                val inserted = SupabaseClient.client.postgrest["conversations"]
                    .insert(newConv) { select() }
                    .decodeSingle<Conversation>()
                Result.success(inserted)
            }
        } catch (e: Exception) {
            Log.e("CHAT_REPO", "Lỗi getOrCreateConversation: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun getMyConversations(userId: String): List<Conversation> {
        return try {
            val list = SupabaseClient.client.postgrest["conversations"]
                .select {
                    filter {
                        or {
                            eq("buyer_id", userId)
                            eq("seller_id", userId)
                        }
                    }
                }
                .decodeList<Conversation>()
                .sortedByDescending { it.updatedAt ?: "" }

            _conversations.value = list
            list
        } catch (e: Exception) {
            Log.e("CHAT_REPO", "Lỗi lấy danh sách cuộc trò chuyện: ${e.message}", e)
            emptyList()
        }
    }

    suspend fun getMyConversationsOnce(userId: String): List<Conversation> {
        return getMyConversationsOrNull(userId) ?: emptyList()
    }

    suspend fun getMyConversationsOrNull(userId: String): List<Conversation>? {
        return try {
            SupabaseClient.client.postgrest["conversations"]
                .select {
                    filter {
                        or {
                            eq("buyer_id", userId)
                            eq("seller_id", userId)
                        }
                    }
                }
                .decodeList<Conversation>()
                .sortedByDescending { it.updatedAt ?: "" }
        } catch (e: Exception) {
            Log.e("CHAT_REPO", "Lỗi kiểm tra danh sách cuộc trò chuyện: ${e.message}", e)
            null
        }
    }

    suspend fun getMessages(conversationId: String): List<Message> {
        return try {
            val messagesList = SupabaseClient.client.postgrest["messages"]
                .select {
                    filter {
                        eq("conversation_id", conversationId)
                    }
                }
                .decodeList<Message>()
                .sortedBy { it.createdAt ?: "" }

            _currentMessages.value = messagesList
            messagesList
        } catch (e: Exception) {
            Log.e("CHAT_REPO", "Lỗi lấy tin nhắn: ${e.message}", e)
            emptyList()
        }
    }

    suspend fun getMessagesOnce(conversationId: String): List<Message> {
        return getMessagesOrNull(conversationId) ?: emptyList()
    }

    suspend fun getMessagesOrNull(conversationId: String): List<Message>? {
        return try {
            SupabaseClient.client.postgrest["messages"]
                .select {
                    filter {
                        eq("conversation_id", conversationId)
                    }
                }
                .decodeList<Message>()
                .sortedBy { it.createdAt ?: "" }
        } catch (e: Exception) {
            Log.e("CHAT_REPO", "Lỗi kiểm tra tin nhắn: ${e.message}", e)
            null
        }
    }

    suspend fun sendMessage(
        conversationId: String,
        senderId: String,
        content: String,
        messageType: String = "TEXT"
    ): Result<Message> {
        return try {
            val newMsg = Message(
                conversationId = conversationId,
                senderId = senderId,
                content = content,
                messageType = messageType,
                createdAt = getCurrentIsoTimestamp()
            )
            val inserted = SupabaseClient.client.postgrest["messages"]
                .insert(newMsg) { select() }
                .decodeSingle<Message>()

            val now = getCurrentIsoTimestamp()
            SupabaseClient.client.postgrest["conversations"].update({
                set("last_message", content)
                set("updated_at", now)
            }) {
                filter { eq("id", conversationId) }
            }

            val currentList = _currentMessages.value
            if (currentList.none { it.id == inserted.id }) {
                _currentMessages.value = currentList + inserted
            }

            Result.success(inserted)
        } catch (e: Exception) {
            Log.e("CHAT_REPO", "Lỗi gửi tin nhắn: ${e.message}", e)
            Result.failure(e)
        }
    }

    fun observeNewMessages(channel: RealtimeChannel, conversationId: String): Flow<Message> {
        val changeFlow: Flow<PostgresAction.Insert> = channel.postgresChangeFlow<PostgresAction.Insert>(schema = "public") {
            table = "messages"
            filter("conversation_id", FilterOperator.EQ, conversationId)
        }
        return changeFlow.map { action ->
            val msg = action.decodeRecord<Message>()
            if (msg.conversationId == conversationId) {
                addLocalMessage(msg)
            }
            msg
        }
    }

    suspend fun refreshMessagesIfChanged(conversationId: String) {
        val latest = getMessagesOrNull(conversationId) ?: return
        val current = _currentMessages.value
        val merged = (current + latest)
            .filter { it.conversationId == null || it.conversationId == conversationId }
            .distinctBy { it.id ?: "${it.createdAt}_${it.senderId}_${it.content}" }
            .sortedBy { it.createdAt ?: "" }
        if (merged.size != current.size || merged.map { it.id } != current.map { it.id }) {
            _currentMessages.value = merged
        }
    }

    fun clearCurrentMessages() {
        _currentMessages.value = emptyList()
    }

    fun addLocalMessage(msg: Message) {
        val currentList = _currentMessages.value
        if (msg.id != null && currentList.none { it.id == msg.id }) {
            _currentMessages.value = (currentList + msg).sortedBy { it.createdAt ?: "" }
        }
    }

    private fun getCurrentIsoTimestamp(): String {
        return try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                DateTimeFormatter.ISO_INSTANT.format(Instant.now())
            } else {
                val sdf = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US)
                sdf.timeZone = java.util.TimeZone.getTimeZone("UTC")
                sdf.format(java.util.Date())
            }
        } catch (e: Exception) {
            System.currentTimeMillis().toString()
        }
    }
}
