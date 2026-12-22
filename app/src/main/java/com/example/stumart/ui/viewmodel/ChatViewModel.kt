package com.example.stumart.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stumart.data.repository.ChatRepository
import com.example.stumart.data.supabase.Conversation
import com.example.stumart.data.supabase.Message
import com.example.stumart.data.supabase.SupabaseClient
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface ChatUiState {
    object Idle : ChatUiState
    object Loading : ChatUiState
    data class Error(val message: String) : ChatUiState
}

class ChatViewModel : ViewModel() {
    private val _uiState = MutableStateFlow<ChatUiState>(ChatUiState.Idle)
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    val conversations: StateFlow<List<Conversation>> = ChatRepository.conversations
    val currentMessages: StateFlow<List<Message>> = ChatRepository.currentMessages

    private var realtimeJob: Job? = null
    private var activeConversationId: String? = null

    fun loadMyConversations(userId: String) {
        viewModelScope.launch {
            _uiState.value = ChatUiState.Loading
            try {
                ChatRepository.getMyConversations(userId)
                _uiState.value = ChatUiState.Idle
            } catch (e: Exception) {
                _uiState.value = ChatUiState.Error(e.message ?: "Lỗi tải tin nhắn")
            }
        }
    }

    fun loadMessagesAndSubscribe(conversationId: String) {
        if (activeConversationId == conversationId) return
        activeConversationId = conversationId

        viewModelScope.launch {
            _uiState.value = ChatUiState.Loading
            try {
                ChatRepository.getMessages(conversationId)
                _uiState.value = ChatUiState.Idle
                subscribeRealtime(conversationId)
            } catch (e: Exception) {
                _uiState.value = ChatUiState.Error(e.message ?: "Lỗi tải lịch sử chat")
            }
        }
    }

    private fun subscribeRealtime(conversationId: String) {
        realtimeJob?.cancel()
        realtimeJob = viewModelScope.launch {
            val channel = SupabaseClient.client.realtime.channel("messages_channel_$conversationId")
            try {
                val flow = ChatRepository.observeNewMessages(channel, conversationId)
                val collectJob = launch {
                    flow.collect {
                        // New message collected and added to state flow in repository
                    }
                }
                channel.subscribe()
                collectJob.join()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                    try {
                        SupabaseClient.client.realtime.removeChannel(channel)
                    } catch (_: Exception) {
                    }
                }
            }
        }
    }

    fun sendMessage(
        conversationId: String,
        senderId: String,
        content: String,
        messageType: String = "TEXT"
    ) {
        if (content.isBlank()) return
        viewModelScope.launch {
            val result = ChatRepository.sendMessage(conversationId, senderId, content, messageType)
            result.onFailure { err ->
                _uiState.value = ChatUiState.Error("Không thể gửi tin nhắn: ${err.message}")
            }
        }
    }

    fun unsubscribeRealtime() {
        realtimeJob?.cancel()
        realtimeJob = null
        activeConversationId = null
    }

    override fun onCleared() {
        super.onCleared()
        unsubscribeRealtime()
    }
}
