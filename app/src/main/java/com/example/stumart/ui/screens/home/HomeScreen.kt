package com.example.stumart.ui.screens.home

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.stumart.data.repository.CartRepository
import com.example.stumart.data.repository.ChatRepository
import com.example.stumart.data.repository.PostRepository
import com.example.stumart.data.repository.ProfileRepository
import com.example.stumart.data.supabase.Conversation
import com.example.stumart.data.supabase.Message
import com.example.stumart.data.supabase.Post
import com.example.stumart.data.supabase.SupabaseClient
import com.example.stumart.ui.screens.ProductDetailScreen
import com.example.stumart.ui.screens.admin.AdminUsersScreen
import com.example.stumart.ui.screens.cart.CartScreen
import com.example.stumart.ui.screens.chat.ChatDetailScreen
import com.example.stumart.ui.screens.chat.InboxScreen
import com.example.stumart.ui.screens.home.tabs.DiscountTab
import com.example.stumart.ui.screens.home.tabs.HomeTab
import com.example.stumart.ui.screens.home.tabs.LiveTab
import com.example.stumart.ui.screens.home.tabs.ProfileTab
import com.example.stumart.ui.screens.orders.OrdersScreen
import com.example.stumart.ui.screens.payment.PaymentScreen
import com.example.stumart.ui.theme.*
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.decodeRecord
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.launch

enum class HomeRoute(val title: String, val icon: ImageVector, val selectedIcon: ImageVector) {
    Home("Trang chủ", Icons.Outlined.Storefront, Icons.Filled.Storefront),
    Discount("Giá rẻ", Icons.Outlined.LocalOffer, Icons.Filled.LocalOffer),
    Live("Live", Icons.Outlined.LiveTv, Icons.Filled.LiveTv),
    Profile("Cá nhân", Icons.Outlined.PersonOutline, Icons.Filled.Person)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    userName: String = "Khoa Mai Dang",
    userUniversity: String = "ĐH Bách Khoa Hà Nội",
    shouldShowSurvey: Boolean = false,
    onSurveyDismissed: () -> Unit = {},
    onProfileChange: (name: String, university: String) -> Unit = { _, _ -> },
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val currentUserId = remember { SupabaseClient.client.auth.currentUserOrNull()?.id }
    val posts by PostRepository.posts.collectAsState()
    val cartItems by CartRepository.cartItems.collectAsState()

    var currentRoute by remember { mutableStateOf(HomeRoute.Home) }
    var currentUserName by remember(userName) { mutableStateOf(userName) }
    var currentUserUniversity by remember(userUniversity) { mutableStateOf(userUniversity) }
    var showPostBottomSheet by remember { mutableStateOf(false) }
    var postToEdit by remember { mutableStateOf<Post?>(null) }
    var selectedPost by remember { mutableStateOf<Post?>(null) }
    var paymentPost by remember { mutableStateOf<Post?>(null) }
    var showOrdersScreen by remember { mutableStateOf(false) }
    var showCartScreen by remember { mutableStateOf(false) }
    var showAdminUsersScreen by remember { mutableStateOf(false) }

    val currentProfile by ProfileRepository.currentProfile.collectAsState()
    val isAdmin = currentProfile?.role.equals("ADMIN", ignoreCase = true)

    var showInboxScreen by remember { mutableStateOf(false) }
    var activeConversation by remember { mutableStateOf<Conversation?>(null) }

    // Quản lý số thông báo tin nhắn mới chưa đọc (chỉ tăng khi có người khác nhắn đến)
    var unreadBadgeCount by remember { mutableStateOf(0) }
    var latestIncomingMessage by remember { mutableStateOf<Pair<String, String>?>(null) } // Pair(senderName, content)

    // Tự động tải hồ sơ (để kiểm tra quyền Admin / bị khóa) và danh sách cuộc trò chuyện của user
    LaunchedEffect(currentUserId) {
        if (!currentUserId.isNullOrBlank()) {
            val profile = ProfileRepository.getProfile(currentUserId)
            if (profile?.isBanned == true) {
                try {
                    SupabaseClient.client.auth.signOut()
                } catch (_: Exception) {
                }
                ProfileRepository.clearCurrentProfile()
                CartRepository.clearCart()
                Toast.makeText(
                    context,
                    "Tài khoản của bạn đã bị khóa bởi quản trị viên!",
                    Toast.LENGTH_LONG
                ).show()
                onLogout()
                return@LaunchedEffect
            }
            ChatRepository.getMyConversations(currentUserId)
        }
    }

    // Lắng nghe thông báo tin nhắn mới chưa đọc theo từng cuộc trò chuyện (Polling 3s)
    val currentActiveConversationId by rememberUpdatedState(activeConversation?.id)
    val isShowingInbox by rememberUpdatedState(showInboxScreen)
    val locallyReadMessageIds = remember(currentUserId) { mutableSetOf<String>() }

    LaunchedEffect(currentUserId) {
        if (currentUserId.isNullOrBlank()) return@LaunchedEffect

        val lastSeenMessageByConv = mutableMapOf<String, String>()
        val lastSeenCreatedAtByConv = mutableMapOf<String, String>()
        val notifiedMessageIds = mutableSetOf<String>()
        var isBaselineInitialized = false

        while (true) {
            try {
                val convs = ChatRepository.getMyConversationsOrNull(currentUserId)
                if (convs != null) {
                    if (!isBaselineInitialized) {
                        // Khởi tạo mốc tin nhắn cuối cùng cho TỪNG cuộc trò chuyện để không báo lại tin nhắn cũ
                        var allLoaded = true
                        for (conv in convs) {
                            val convId = conv.id ?: continue
                            val messages = ChatRepository.getMessagesOrNull(convId)
                            if (messages == null) {
                                allLoaded = false
                                continue
                            }
                            messages.mapNotNullTo(notifiedMessageIds) { it.id }
                            val latestMsg = messages.lastOrNull()
                            if (latestMsg?.id != null) {
                                lastSeenMessageByConv[convId] = latestMsg.id
                                latestMsg.createdAt?.let { lastSeenCreatedAtByConv[convId] = it }
                            }
                        }
                        if (allLoaded) {
                            isBaselineInitialized = true
                        }
                    } else {
                        val newIncomingItems = mutableListOf<Message>()
                        var shouldRefreshConversations = false

                        for (conv in convs) {
                            val convId = conv.id ?: continue
                            val messages = ChatRepository.getMessagesOrNull(convId) ?: continue
                            val latestMsg = messages.lastOrNull() ?: continue
                            val latestId = latestMsg.id ?: continue

                            val prevSeenId = lastSeenMessageByConv[convId]
                            if (latestId == prevSeenId) continue

                            val prevCreatedAt = lastSeenCreatedAtByConv[convId]
                            val prevIndex = if (prevSeenId != null) {
                                messages.indexOfLast { it.id == prevSeenId }
                            } else {
                                -1
                            }

                            val unseenMessages = when {
                                prevSeenId == null -> messages
                                prevIndex >= 0 -> messages.subList(prevIndex + 1, messages.size)
                                isMessageTimestampAfter(latestMsg.createdAt, prevCreatedAt) -> listOf(latestMsg)
                                else -> emptyList()
                            }

                            lastSeenMessageByConv[convId] = latestId
                            latestMsg.createdAt?.let { lastSeenCreatedAtByConv[convId] = it }

                            if (unseenMessages.isEmpty()) continue
                            shouldRefreshConversations = true

                            // Nếu người dùng đang mở đúng cuộc trò chuyện này thì xem như đã đọc
                            if (currentActiveConversationId == convId) {
                                unseenMessages.mapNotNullTo(notifiedMessageIds) { it.id }
                                continue
                            }

                            for (msg in unseenMessages) {
                                val msgId = msg.id ?: continue
                                if (!notifiedMessageIds.add(msgId) || msgId in locallyReadMessageIds) continue
                                if (msg.senderId != null && msg.senderId != currentUserId) {
                                    newIncomingItems.add(msg)
                                }
                            }
                        }

                        if (shouldRefreshConversations) {
                            ChatRepository.getMyConversations(currentUserId)
                        }

                        if (newIncomingItems.isNotEmpty() && !isShowingInbox) {
                            val sortedNew = newIncomingItems.sortedBy { it.createdAt ?: "" }
                            val latestNewMsg = sortedNew.last()
                            val senderProfile = latestNewMsg.senderId?.let { ProfileRepository.getProfile(it) }
                            val senderName = senderProfile?.fullName ?: "Một sinh viên"
                            val previewContent = latestNewMsg.content?.takeIf { it.isNotBlank() } ?: "Đã gửi một ảnh/tệp"

                            unreadBadgeCount += sortedNew.size
                            latestIncomingMessage = Pair(senderName, previewContent)

                            val toastText = if (sortedNew.size == 1) {
                                "💬 Tin nhắn mới từ $senderName:\n$previewContent"
                            } else {
                                "💬 Bạn có ${sortedNew.size} tin nhắn mới (gần nhất từ $senderName)"
                            }
                            Toast.makeText(context, toastText, Toast.LENGTH_LONG).show()
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
            kotlinx.coroutines.delay(3000L)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (activeConversation != null) {
            // Khi người dùng vào phòng chat chi tiết, xóa badge và ẩn banner thông báo
            LaunchedEffect(activeConversation?.id) {
                unreadBadgeCount = 0
                latestIncomingMessage = null
            }
            val relatedPost = posts.find { it.id == activeConversation?.postId }
            ChatDetailScreen(
                conversation = activeConversation!!,
                post = relatedPost,
                onBackClick = {
                    ChatRepository.currentMessages.value.mapNotNullTo(locallyReadMessageIds) { it.id }
                    activeConversation = null
                }
            )
        } else if (showInboxScreen) {
            // Khi người dùng mở hộp thư, xóa badge và ẩn banner thông báo
            LaunchedEffect(showInboxScreen) {
                unreadBadgeCount = 0
                latestIncomingMessage = null
            }
            InboxScreen(
                onBackClick = { showInboxScreen = false },
                onConversationClick = { conv ->
                    showInboxScreen = false
                    activeConversation = conv
                }
            )
        } else if (showOrdersScreen) {
            OrdersScreen(
                onBackClick = { showOrdersScreen = false }
            )
        } else if (showAdminUsersScreen && isAdmin) {
            AdminUsersScreen(
                onBackClick = { showAdminUsersScreen = false }
            )
        } else if (paymentPost != null) {
            PaymentScreen(
                post = paymentPost!!,
                onBackClick = { paymentPost = null },
                onPaymentSuccess = {
                    paymentPost?.let { CartRepository.removeFromCart(it) }
                    paymentPost = null
                    selectedPost = null
                    showCartScreen = false
                    showOrdersScreen = true
                },
                onNavigateToChat = { post ->
                    val sellerId = post.userId
                    if (!currentUserId.isNullOrBlank() && !sellerId.isNullOrBlank() && post.id != null) {
                        coroutineScope.launch {
                            val res = ChatRepository.getOrCreateConversation(post.id, currentUserId, sellerId)
                            res.onSuccess { conv ->
                                paymentPost = null
                                selectedPost = null
                                activeConversation = conv
                            }.onFailure { err ->
                                Toast.makeText(context, "Lỗi mở phòng chat: ${err.message}", Toast.LENGTH_SHORT).show()
                            }
                        }
                    } else {
                        paymentPost = null
                        selectedPost = null
                        showOrdersScreen = true
                    }
                }
            )
        } else if (selectedPost != null) {
            LaunchedEffect(selectedPost) {
                com.example.stumart.data.repository.UserPreferenceRepository.recordView(selectedPost!!)
            }
            ProductDetailScreen(
                post = selectedPost!!,
                onBackClick = { selectedPost = null },
                onContactSeller = { post ->
                    val sellerId = post.userId
                    if (!currentUserId.isNullOrBlank() && !sellerId.isNullOrBlank() && post.id != null) {
                        coroutineScope.launch {
                            val res = ChatRepository.getOrCreateConversation(post.id, currentUserId, sellerId)
                            res.onSuccess { conv ->
                                selectedPost = null
                                activeConversation = conv
                            }.onFailure { err ->
                                Toast.makeText(context, "Lỗi mở phòng chat: ${err.message}", Toast.LENGTH_SHORT).show()
                            }
                        }
                    } else {
                        Toast.makeText(context, "Vui lòng đăng nhập để chat với người bán", Toast.LENGTH_SHORT).show()
                    }
                },
                onBuyClick = { post ->
                    paymentPost = post
                },
                onEditClick = { post ->
                    val target = post
                    selectedPost = null
                    postToEdit = target
                    showPostBottomSheet = true
                }
            )
        } else if (showCartScreen) {
            CartScreen(
                onBackClick = { showCartScreen = false },
                onPostClick = { post -> selectedPost = post },
                onBuyClick = { post -> paymentPost = post }
            )
        } else {
            Scaffold(
                bottomBar = {
                    CustomBottomNavigation(
                        currentRoute = currentRoute,
                        onRouteSelected = { currentRoute = it },
                        onPostClick = {
                            postToEdit = null
                            showPostBottomSheet = true
                        }
                    )
                },
                containerColor = StuMartLightBackground
            ) { paddingValues ->
                Box(modifier = Modifier.padding(paddingValues)) {
                    when (currentRoute) {
                        HomeRoute.Home -> HomeTab(
                            userName = currentUserName,
                            userUniversity = currentUserUniversity,
                            unreadCount = unreadBadgeCount,
                            cartCount = cartItems.size,
                            onPostClick = { selectedPost = it },
                            onCartClick = { showCartScreen = true },
                            onChatClick = {
                                unreadBadgeCount = 0
                                latestIncomingMessage = null
                                showInboxScreen = true
                            },
                            onNotificationClick = {
                                Toast.makeText(context, "Không có thông báo mới", Toast.LENGTH_SHORT).show()
                            }
                        )
                        HomeRoute.Discount -> DiscountTab(
                            onPostClick = { selectedPost = it },
                            onBuyClick = { paymentPost = it }
                        )
                        HomeRoute.Live -> LiveTab(onPostClick = { selectedPost = it })
                        HomeRoute.Profile -> ProfileTab(
                            userName = currentUserName,
                            userUniversity = currentUserUniversity,
                            isAdmin = isAdmin,
                            onProfileChange = { newName, newUni ->
                                currentUserName = newName
                                currentUserUniversity = newUni
                                onProfileChange(newName, newUni)
                            },
                            onPostClick = { selectedPost = it },
                            onEditPostClick = { post ->
                                postToEdit = post
                                showPostBottomSheet = true
                            },
                            onNewPostClick = {
                                postToEdit = null
                                showPostBottomSheet = true
                            },
                            onOpenOrders = { showOrdersScreen = true },
                            onOpenAdminUsers = { showAdminUsersScreen = true },
                            onLogout = {
                                ProfileRepository.clearCurrentProfile()
                                CartRepository.clearCart()
                                onLogout()
                            }
                        )
                    }
                }
            }
        }

        // Floating Real-time Message Notification Banner
        if (latestIncomingMessage != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .statusBarsPadding()
                    .align(Alignment.TopCenter)
                    .zIndex(100f)
            ) {
                Surface(
                    onClick = {
                        latestIncomingMessage = null
                        showInboxScreen = true
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = StuMartGreenContainer,
                    border = BorderStroke(1.5.dp, StuMartGreen),
                    shadowElevation = 8.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("💬", fontSize = 26.sp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Tin nhắn mới từ ${latestIncomingMessage?.first}:",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = StuMartGreen
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "\"${latestIncomingMessage?.second}\"",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = StuMartTextDark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        IconButton(
                            onClick = { latestIncomingMessage = null },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Đóng",
                                tint = StuMartTextGray,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showPostBottomSheet) {
        ModalBottomSheet(
            onDismissRequest = { showPostBottomSheet = false },
            containerColor = Color.White,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            PostBottomSheetContent(
                postToEdit = postToEdit,
                onDismiss = {
                    showPostBottomSheet = false
                    postToEdit = null
                    coroutineScope.launch {
                        PostRepository.fetchPosts()
                    }
                }
            )
        }
    }
}

private fun isMessageTimestampAfter(candidate: String?, baseline: String?): Boolean {
    if (candidate.isNullOrBlank()) return false
    if (baseline.isNullOrBlank()) return true
    return try {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            java.time.Instant.parse(candidate).isAfter(java.time.Instant.parse(baseline))
        } else {
            candidate > baseline
        }
    } catch (_: Exception) {
        candidate > baseline
    }
}

@Composable
fun CustomBottomNavigation(
    currentRoute: HomeRoute,
    onRouteSelected: (HomeRoute) -> Unit,
    onPostClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .wrapContentHeight()
    ) {
        Surface(
            color = Color.White,
            shadowElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp)
                .align(Alignment.BottomCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .height(68.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Nhóm trái: Trang chủ & Giá rẻ (chiếm 1 nửa)
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NavItemView(route = HomeRoute.Home, isSelected = currentRoute == HomeRoute.Home, onClick = { onRouteSelected(HomeRoute.Home) })
                    NavItemView(route = HomeRoute.Discount, isSelected = currentRoute == HomeRoute.Discount, onClick = { onRouteSelected(HomeRoute.Discount) })
                }

                // Khoảng trống ở giữa đúng bằng 56.dp
                Spacer(modifier = Modifier.width(56.dp))

                // Nhóm phải: Live & Cá nhân (chiếm 1 nửa)
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NavItemView(route = HomeRoute.Live, isSelected = currentRoute == HomeRoute.Live, onClick = { onRouteSelected(HomeRoute.Live) })
                    NavItemView(route = HomeRoute.Profile, isSelected = currentRoute == HomeRoute.Profile, onClick = { onRouteSelected(HomeRoute.Profile) })
                }
            }
        }

        // Nút đăng bán nằm CHÍNH GIỮA TUYỆT ĐỐI, bên ngoài Surface để không bị cắt phần trên
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .size(56.dp)
                .shadow(6.dp, CircleShape)
                .clip(CircleShape)
                .background(StuMartYellow)
                .clickable { onPostClick() },
            contentAlignment = Alignment.Center
        ) {
            Text("🦆", fontSize = 28.sp)
        }
    }
}

@Composable
fun NavItemView(
    route: HomeRoute,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val itemColor = if (isSelected) StuMartGreen else StuMartTextGray
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = if (isSelected) route.selectedIcon else route.icon,
            contentDescription = route.title,
            tint = itemColor,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = route.title,
            fontSize = 11.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = itemColor
        )
    }
}
