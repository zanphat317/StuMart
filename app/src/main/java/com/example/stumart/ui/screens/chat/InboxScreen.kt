package com.example.stumart.ui.screens.chat

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.stumart.data.repository.ChatRepository
import com.example.stumart.data.repository.PostRepository
import com.example.stumart.data.repository.ProfileRepository
import com.example.stumart.data.supabase.Conversation
import com.example.stumart.data.supabase.Post
import com.example.stumart.data.supabase.SupabaseClient
import com.example.stumart.data.supabase.UserProfile
import com.example.stumart.ui.theme.*
import io.github.jan.supabase.gotrue.auth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxScreen(
    onBackClick: () -> Unit,
    onConversationClick: (Conversation) -> Unit
) {
    val currentUserId = remember { SupabaseClient.client.auth.currentUserOrNull()?.id }
    val conversations by ChatRepository.conversations.collectAsState()
    val posts by PostRepository.posts.collectAsState()
    var isLoading by remember { mutableStateOf(true) }

    BackHandler { onBackClick() }

    LaunchedEffect(currentUserId) {
        if (!currentUserId.isNullOrBlank()) {
            isLoading = true
            ChatRepository.getMyConversations(currentUserId)
            isLoading = false
        } else {
            isLoading = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Hộp thư tin nhắn",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = StuMartTextDark
                    )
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
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        },
        containerColor = StuMartLightBackground
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = StuMartGreen)
                }
            } else if (conversations.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("💬", fontSize = 48.sp)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Chưa có tin nhắn nào",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = StuMartTextDark
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Hỏi người bán về món đồ bạn quan tâm để bắt đầu trò chuyện nhé!",
                            fontSize = 13.sp,
                            color = StuMartTextGray
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(conversations, key = { it.id ?: it.hashCode() }) { conversation ->
                        val post = posts.find { it.id == conversation.postId }
                        ConversationItemCard(
                            conversation = conversation,
                            post = post,
                            currentUserId = currentUserId,
                            onClick = { onConversationClick(conversation) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ConversationItemCard(
    conversation: Conversation,
    post: Post?,
    currentUserId: String?,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    var otherUserProfile by remember { mutableStateOf<UserProfile?>(null) }

    val otherUserId = remember(conversation, currentUserId) {
        if (conversation.buyerId == currentUserId) conversation.sellerId else conversation.buyerId
    }

    LaunchedEffect(otherUserId) {
        if (!otherUserId.isNullOrBlank()) {
            otherUserProfile = ProfileRepository.getProfile(otherUserId)
        }
    }

    val displayName = remember(otherUserProfile, conversation, currentUserId) {
        otherUserProfile?.fullName
            ?: if (conversation.buyerId == currentUserId) (post?.sellerName ?: "Người bán") else "Người mua"
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Avatar người chat
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(StuMartYellow),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = displayName.firstOrNull()?.uppercase() ?: "S",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = StuMartTextDark
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Thông tin tên, tin nhắn cuối, bài đăng
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = displayName,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = StuMartTextDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    // Tag tên sản phẩm
                    if (post != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(StuMartGreenContainer)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = post.title,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = StuMartGreen,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 100.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = conversation.lastMessage ?: "Chưa có tin nhắn",
                    fontSize = 13.sp,
                    color = StuMartTextGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Ảnh nhỏ bài đăng ở góc phải
            val isMysteryBox = post?.listingType == "MYSTERY_BOX" || post?.type == "Túi mù"
            if (isMysteryBox || !post?.imageUrl.isNullOrBlank()) {
                Spacer(modifier = Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isMysteryBox) Color(0xFF4A148C) else StuMartCream),
                    contentAlignment = Alignment.Center
                ) {
                    if (isMysteryBox) {
                        Text("🎁", fontSize = 20.sp)
                    } else {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(post?.imageUrl)
                                .crossfade(true)
                                .build(),
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }
                }
            }
        }
    }
}
