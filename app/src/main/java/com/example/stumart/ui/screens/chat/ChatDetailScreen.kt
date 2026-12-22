package com.example.stumart.ui.screens.chat

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.stumart.data.repository.ChatRepository
import com.example.stumart.data.repository.ProfileRepository
import com.example.stumart.data.repository.ReportRepository
import com.example.stumart.data.supabase.Conversation
import com.example.stumart.data.supabase.Message
import com.example.stumart.data.supabase.Post
import com.example.stumart.data.supabase.Report
import com.example.stumart.data.supabase.SupabaseClient
import com.example.stumart.data.supabase.UserProfile
import com.example.stumart.ui.components.ReportDialog
import com.example.stumart.ui.components.ReportRed
import com.example.stumart.ui.theme.*
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatDetailScreen(
    conversation: Conversation,
    post: Post?,
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val currentUserId = remember { SupabaseClient.client.auth.currentUserOrNull()?.id }

    var inputText by remember { mutableStateOf("") }
    val messages by ChatRepository.currentMessages.collectAsState()
    val listState = rememberLazyListState()

    var otherUserProfile by remember { mutableStateOf<UserProfile?>(null) }
    var showReportDialog by remember { mutableStateOf(false) }
    var isSubmittingReport by remember { mutableStateOf(false) }

    val conversationId = conversation.id ?: ""

    val otherUserId = remember(conversation, currentUserId) {
        if (conversation.buyerId == currentUserId) conversation.sellerId else conversation.buyerId
    }

    BackHandler { onBackClick() }

    // Tải lịch sử tin nhắn & hồ sơ đối phương
    LaunchedEffect(conversationId, otherUserId) {
        if (conversationId.isNotBlank()) {
            ChatRepository.clearCurrentMessages()
            ChatRepository.getMessages(conversationId)
        }
        if (!otherUserId.isNullOrBlank()) {
            otherUserProfile = ProfileRepository.getProfile(otherUserId)
        }
    }

    // Nhận tin nhắn mới tức thì: Realtime (đăng ký flow TRƯỚC khi subscribe) + Polling dự phòng 2s
    LaunchedEffect(conversationId) {
        if (conversationId.isBlank()) return@LaunchedEffect

        val channel = SupabaseClient.client.realtime.channel("messages_channel_$conversationId")

        val pollingJob = launch {
            while (true) {
                kotlinx.coroutines.delay(2000L)
                ChatRepository.refreshMessagesIfChanged(conversationId)
            }
        }

        val realtimeJob = launch {
            try {
                val flow = ChatRepository.observeNewMessages(channel, conversationId)
                val collectJob = launch {
                    flow.collect {
                        // Tin nhắn mới được tự động thêm vào ChatRepository.currentMessages
                    }
                }
                channel.subscribe()
                collectJob.join()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e("CHAT_REALTIME", "Lỗi kết nối Realtime chat: ${e.message}", e)
            }
        }

        try {
            kotlinx.coroutines.awaitCancellation()
        } finally {
            pollingJob.cancel()
            realtimeJob.cancel()
            kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                try {
                    SupabaseClient.client.realtime.removeChannel(channel)
                } catch (_: Exception) {
                }
            }
        }
    }

    // Auto scroll to bottom when new messages arrive
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    val otherName = remember(otherUserProfile, conversation, currentUserId) {
        otherUserProfile?.fullName
            ?: if (conversation.buyerId == currentUserId) (post?.sellerName ?: "Người bán") else "Người mua"
    }

    val quickReplies = listOf(
        "Còn hàng không bạn?",
        "Bớt chút được không?",
        "Hẹn giao ở cổng trường nhé",
        "Chiều nay mình qua xem đồ nhé!"
    )

    fun sendMsg(text: String, msgType: String = "TEXT") {
        if (text.isBlank() || currentUserId.isNullOrBlank() || conversationId.isBlank()) return
        val textToSend = text.trim()
        inputText = ""
        coroutineScope.launch {
            val result = ChatRepository.sendMessage(
                conversationId = conversationId,
                senderId = currentUserId,
                content = textToSend,
                messageType = msgType
            )
            result.onFailure { err ->
                Toast.makeText(context, "Lỗi gửi tin nhắn: ${err.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(StuMartYellow),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = otherName.firstOrNull()?.uppercase() ?: "S",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = StuMartTextDark
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = otherName,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = StuMartTextDark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(StuMartGreen)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Đang hoạt động trên StuMart",
                                    fontSize = 11.sp,
                                    color = StuMartTextGray
                                )
                            }
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Quay lại",
                            tint = StuMartTextDark
                        )
                    }
                },
                actions = {
                    Surface(
                        onClick = {
                            if (currentUserId.isNullOrBlank()) {
                                Toast.makeText(context, "Vui lòng đăng nhập để báo cáo", Toast.LENGTH_SHORT).show()
                            } else {
                                showReportDialog = true
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = ReportRed,
                        modifier = Modifier
                            .padding(end = 10.dp)
                            .height(32.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Flag,
                                contentDescription = "Báo cáo người dùng",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Báo cáo",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        },
        containerColor = StuMartLightBackground,
        bottomBar = {
            // Thanh nhập tin nhắn & Quick suggestions
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = Color.White,
                shadowElevation = 8.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    // Quick reply chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        quickReplies.forEach { reply ->
                            SuggestionChip(
                                onClick = { sendMsg(reply) },
                                label = { Text(reply, fontSize = 11.sp) },
                                colors = SuggestionChipDefaults.suggestionChipColors(
                                    containerColor = StuMartGreenContainer,
                                    labelColor = StuMartGreen
                                ),
                                border = null,
                                modifier = Modifier.height(28.dp)
                            )
                        }
                    }

                    // Input Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            placeholder = { Text("Nhập tin nhắn...", fontSize = 14.sp, color = Color.Gray) },
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp, max = 100.dp),
                            shape = RoundedCornerShape(24.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = StuMartGreen,
                                unfocusedBorderColor = Color(0xFFE5E7EB)
                            )
                        )

                        Spacer(modifier = Modifier.width(8.dp))

                        IconButton(
                            onClick = { sendMsg(inputText) },
                            enabled = inputText.isNotBlank(),
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(if (inputText.isNotBlank()) StuMartGreen else Color(0xFFE5E7EB))
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Gửi",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // Thẻ tóm tắt sản phẩm đang giao dịch
            if (post != null) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val isMysteryBox = post.listingType == "MYSTERY_BOX" || post.type == "Túi mù"
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isMysteryBox) Color(0xFF4A148C) else StuMartCream)
                        ) {
                            if (isMysteryBox) {
                                Text("🎁", fontSize = 22.sp, modifier = Modifier.align(Alignment.Center))
                            } else if (!post.imageUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(post.imageUrl)
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Text("🦆", fontSize = 24.sp, modifier = Modifier.align(Alignment.Center))
                            }
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = post.title,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = StuMartTextDark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "%,d đ".format(post.price.toInt()).replace(',', '.'),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = StuMartGreen
                            )
                        }
                    }
                }
            }

            // Messages list
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                items(messages, key = { it.id ?: it.hashCode() }) { msg ->
                    val isMe = msg.senderId == currentUserId
                    MessageBubble(message = msg, isMe = isMe)
                }
            }
        }
    }

    if (showReportDialog) {
        val recentChatSnapshot = remember(messages, otherName, currentUserId, post) {
            val recent = messages.takeLast(15)
            buildString {
                if (post != null) {
                    append("Liên quan sản phẩm #${post.id ?: "?"}: ${post.title}\n")
                }
                append("Đối tượng bị báo cáo: $otherName\n")
                if (recent.isEmpty()) {
                    append("(Chưa có tin nhắn trong đoạn chat)")
                } else {
                    append("--- ${recent.size} tin nhắn gần nhất ---\n")
                    recent.forEach { msg ->
                        val senderLabel = if (msg.senderId == currentUserId) "Người báo cáo" else otherName
                        append("[$senderLabel]: ${msg.content ?: ""}\n")
                    }
                }
            }.trim()
        }

        ReportDialog(
            targetType = "USER",
            targetTitle = otherName,
            autoEvidenceNote = "Tự động trích xuất ${messages.takeLast(15).size} tin nhắn gần nhất làm bằng chứng gửi Admin.",
            isSubmitting = isSubmittingReport,
            onDismiss = { showReportDialog = false },
            onSubmit = { reason, details, evidenceUri ->
                if (currentUserId.isNullOrBlank()) {
                    Toast.makeText(context, "Vui lòng đăng nhập để gửi báo cáo", Toast.LENGTH_SHORT).show()
                    return@ReportDialog
                }
                isSubmittingReport = true
                coroutineScope.launch {
                    var uploadedEvidenceUrl: String? = null
                    if (evidenceUri != null) {
                        val uploadRes = ReportRepository.uploadEvidenceImage(context, evidenceUri)
                        if (uploadRes.isFailure) {
                            isSubmittingReport = false
                            Toast.makeText(
                                context,
                                "Lỗi tải ảnh minh chứng: ${uploadRes.exceptionOrNull()?.message}",
                                Toast.LENGTH_LONG
                            ).show()
                            return@launch
                        }
                        uploadedEvidenceUrl = uploadRes.getOrNull()
                    }

                    val myProfile = ProfileRepository.currentProfile.value
                        ?: ProfileRepository.getProfile(currentUserId)
                    val reporterName = myProfile?.fullName?.ifBlank { null }
                        ?: SupabaseClient.client.auth.currentUserOrNull()?.email
                        ?: "Sinh viên StuMart"

                    val report = Report(
                        reporterId = currentUserId,
                        reporterName = reporterName,
                        targetType = "USER",
                        targetPostId = post?.id,
                        targetPostTitle = post?.title,
                        targetUserId = otherUserId,
                        targetUserName = otherName,
                        conversationId = conversationId,
                        reason = reason,
                        details = details.ifBlank { null },
                        evidenceUrl = uploadedEvidenceUrl,
                        evidenceSnapshot = recentChatSnapshot
                    )

                    val submitRes = ReportRepository.submitReport(report)
                    isSubmittingReport = false
                    submitRes.onSuccess {
                        showReportDialog = false
                        Toast.makeText(
                            context,
                            "Đã gửi báo cáo & lịch sử chat đến Admin!",
                            Toast.LENGTH_LONG
                        ).show()
                    }.onFailure { err ->
                        Toast.makeText(
                            context,
                            "Gửi báo cáo thất bại: ${err.message}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        )
    }
}

@Composable
fun MessageBubble(
    message: Message,
    isMe: Boolean
) {
    when (message.messageType) {
        "SYSTEM" -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StuMartCream,
                    border = androidx.compose.foundation.BorderStroke(1.dp, StuMartOrange.copy(alpha = 0.3f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.Info, contentDescription = null, tint = StuMartOrange, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = message.content ?: "",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = StuMartTextDark,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
        "OFFER" -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalAlignment = if (isMe) Alignment.End else Alignment.Start
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isMe) StuMartGreenContainer else Color.White,
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, StuMartGreen)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.LocalOffer, contentDescription = null, tint = StuMartGreen, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = message.content ?: "",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = StuMartGreen
                        )
                    }
                }
            }
        }
        else -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                horizontalAlignment = if (isMe) Alignment.End else Alignment.Start
            ) {
                Box(
                    modifier = Modifier
                        .widthIn(max = 280.dp)
                        .clip(
                            RoundedCornerShape(
                                topStart = 16.dp,
                                topEnd = 16.dp,
                                bottomStart = if (isMe) 16.dp else 4.dp,
                                bottomEnd = if (isMe) 4.dp else 16.dp
                            )
                        )
                        .background(if (isMe) StuMartGreen else Color.White)
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = message.content ?: "",
                        fontSize = 14.sp,
                        color = if (isMe) Color.White else StuMartTextDark,
                        lineHeight = 20.sp
                    )
                }
            }
        }
    }
}
