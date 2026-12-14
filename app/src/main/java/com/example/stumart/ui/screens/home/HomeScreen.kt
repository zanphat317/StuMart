package com.example.stumart.ui.screens.home

import android.widget.Toast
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.example.stumart.ui.theme.StuMartGreen
import com.example.stumart.ui.theme.StuMartLightBackground
import com.example.stumart.ui.theme.StuMartYellow
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.decodeRecord
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.launch

enum class HomeRoute {
    Home, Discount, Live, Profile
}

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

    // Lắng nghe Realtime toàn cục để nhận thông báo + tăng badge khi CÓ NGƯỜI KHÁC NHẮN TIN ĐẾN
    DisposableEffect(currentUserId) {
        if (currentUserId.isNullOrBlank()) return@DisposableEffect onDispose {}

        val globalChannel = SupabaseClient.client.realtime.channel("global_messages_listener")
        coroutineScope.launch {
            try {
                globalChannel.subscribe()
                val changeFlow = globalChannel.postgresChangeFlow<PostgresAction.Insert>(schema = "public") {
                    table = "messages"
                }
                changeFlow.collect { action ->
                    val msg = action.decodeRecord<Message>()
                    // Chỉ hiển thị thông báo & tăng số badge khi tin nhắn từ người khác gửi đến
                    if (msg.senderId != null && msg.senderId != currentUserId) {
                        val senderProfile = ProfileRepository.getProfile(msg.senderId)
                        val senderName = senderProfile?.fullName ?: "Một sinh viên"

                        // Tăng số badge chưa đọc
                        unreadBadgeCount += 1

                        // Hiển thị Toast thông báo tên người gửi + nội dung tin nhắn
                        Toast.makeText(
                            context,
                            "💬 Tin nhắn mới từ $senderName:\n${msg.content ?: ""}",
                            Toast.LENGTH_LONG
                        ).show()

                        // Tải lại danh sách cuộc trò chuyện
                        ChatRepository.getMyConversations(currentUserId)
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        onDispose {
            coroutineScope.launch {
                try {
                    globalChannel.unsubscribe()
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    if (activeConversation != null) {
        // Khi người dùng vào phòng chat chi tiết, xóa badge chưa đọc
        LaunchedEffect(Unit) { unreadBadgeCount = 0 }
        val relatedPost = posts.find { it.id == activeConversation?.postId }
        ChatDetailScreen(
            conversation = activeConversation!!,
            post = relatedPost,
            onBackClick = { activeConversation = null }
        )
        return
    }

    if (showInboxScreen) {
        // Khi người dùng mở hộp thư, xóa badge chưa đọc
        LaunchedEffect(Unit) { unreadBadgeCount = 0 }
        InboxScreen(
            onBackClick = { showInboxScreen = false },
            onConversationClick = { conv ->
                showInboxScreen = false
                activeConversation = conv
            }
        )
        return
    }

    if (showOrdersScreen) {
        OrdersScreen(
            onBackClick = { showOrdersScreen = false }
        )
        return
    }

    if (showAdminUsersScreen && isAdmin) {
        AdminUsersScreen(
            onBackClick = { showAdminUsersScreen = false }
        )
        return
    }

    if (paymentPost != null) {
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
        return
    }

    if (selectedPost != null) {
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
        return
    }

    if (showCartScreen) {
        CartScreen(
            onBackClick = { showCartScreen = false },
            onPostClick = { post -> selectedPost = post },
            onBuyClick = { post -> paymentPost = post }
        )
        return
    }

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
                        showInboxScreen = true
                    }
                )
                HomeRoute.Discount -> DiscountTab()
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

    if (showPostBottomSheet) {
        // Hiển thị giao diện Đăng bán / Chỉnh sửa (Bottom Sheet)
        @OptIn(ExperimentalMaterial3Api::class)
        ModalBottomSheet(
            onDismissRequest = {
                showPostBottomSheet = false
                postToEdit = null
            },
            containerColor = StuMartLightBackground,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            PostBottomSheetContent(
                postToEdit = postToEdit,
                onDismiss = {
                    showPostBottomSheet = false
                    postToEdit = null
                }
            )
        }
    }

    if (shouldShowSurvey) {
        InterestsSurveyDialog(
            onDismiss = onSurveyDismissed,
            onSaveInterests = { selectedCategories ->
                // Đóng dialog khảo sát danh mục yêu thích sau khi bấm lưu/bắt đầu
                onSurveyDismissed()
            }
        )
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
            .wrapContentHeight(),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            color = Color.White,
            shadowElevation = 8.dp,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 6.dp)
                    .height(60.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BottomNavItem(
                    icon = Icons.Default.Storefront,
                    label = "Trang chủ",
                    isSelected = currentRoute == HomeRoute.Home,
                    onClick = { onRouteSelected(HomeRoute.Home) },
                    modifier = Modifier.weight(1f)
                )
                BottomNavItem(
                    icon = Icons.Outlined.LocalOffer,
                    label = "Giá rẻ",
                    isSelected = currentRoute == HomeRoute.Discount,
                    onClick = { onRouteSelected(HomeRoute.Discount) },
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.weight(1.1f))

                BottomNavItem(
                    icon = Icons.Default.FlashOn,
                    label = "Live",
                    isSelected = currentRoute == HomeRoute.Live,
                    onClick = { onRouteSelected(HomeRoute.Live) },
                    modifier = Modifier.weight(1f)
                )
                BottomNavItem(
                    icon = Icons.Default.Person,
                    label = "Cá nhân",
                    isSelected = currentRoute == HomeRoute.Profile,
                    onClick = { onRouteSelected(HomeRoute.Profile) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Hero Voltage Duck Floating Action Button
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .navigationBarsPadding()
                .offset(y = (-14).dp)
                .clickable { onPostClick() }
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .shadow(8.dp, CircleShape, spotColor = Color(0x66FFD21E))
                    .clip(CircleShape)
                    .background(StuMartYellow)
                    .padding(3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.25f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("🦆", fontSize = 28.sp)
                }
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "Đăng bán",
                fontSize = 11.sp,
                color = StuMartGreen,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
fun BottomNavItem(
    icon: ImageVector,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val color = if (isSelected) StuMartGreen else Color(0xFF6B7280)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxHeight()
            .clickable { onClick() }
            .padding(vertical = 4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = color,
            modifier = Modifier.size(23.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            color = color,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
        )
        if (isSelected) {
            Spacer(modifier = Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(StuMartGreen)
            )
        }
    }
}
