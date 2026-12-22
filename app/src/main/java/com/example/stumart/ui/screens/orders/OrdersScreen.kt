package com.example.stumart.ui.screens.orders

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.stumart.data.repository.OrderRepository
import com.example.stumart.data.repository.PostRepository
import com.example.stumart.data.repository.Review
import com.example.stumart.data.repository.ReviewRepository
import com.example.stumart.data.supabase.Order
import com.example.stumart.data.supabase.Post
import com.example.stumart.data.supabase.SupabaseClient
import com.example.stumart.ui.theme.*
import io.github.jan.supabase.gotrue.auth
import kotlinx.coroutines.launch

enum class OrderTab {
    Selling, Buying
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrdersScreen(
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val currentUserId = remember { SupabaseClient.client.auth.currentUserOrNull()?.id }

    var selectedTab by remember { mutableStateOf(OrderTab.Selling) }
    var isLoading by remember { mutableStateOf(true) }

    val buyerOrders by OrderRepository.buyerOrders.collectAsState()
    val sellerOrders by OrderRepository.sellerOrders.collectAsState()
    val buyerReviewsByOrder by ReviewRepository.buyerReviewsByOrder.collectAsState()
    val posts by PostRepository.posts.collectAsState()

    BackHandler { onBackClick() }

    LaunchedEffect(currentUserId) {
        if (!currentUserId.isNullOrBlank()) {
            isLoading = true
            OrderRepository.fetchOrdersForSeller(currentUserId)
            OrderRepository.fetchOrdersForBuyer(currentUserId)
            ReviewRepository.fetchReviewsByBuyer(currentUserId, context)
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
                        text = "Quản lý đơn hàng",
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // Tab switch: Đơn bán của tôi | Đơn mua của tôi
            TabRow(
                selectedTabIndex = selectedTab.ordinal,
                containerColor = Color.White,
                contentColor = StuMartGreen
            ) {
                Tab(
                    selected = selectedTab == OrderTab.Selling,
                    onClick = { selectedTab = OrderTab.Selling },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Storefront, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Đơn bán (${sellerOrders.size})", fontWeight = FontWeight.Bold)
                        }
                    }
                )
                Tab(
                    selected = selectedTab == OrderTab.Buying,
                    onClick = { selectedTab = OrderTab.Buying },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.ShoppingBag, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Đơn mua (${buyerOrders.size})", fontWeight = FontWeight.Bold)
                        }
                    }
                )
            }

            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = StuMartGreen)
                }
            } else {
                val currentOrdersList = if (selectedTab == OrderTab.Selling) sellerOrders else buyerOrders

                if (currentOrdersList.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("🦆", fontSize = 48.sp)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = if (selectedTab == OrderTab.Selling) "Bạn chưa có đơn bán nào" else "Bạn chưa có đơn mua nào",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = StuMartTextDark
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Các giao dịch VietQR và COD sẽ xuất hiện ở đây.",
                                fontSize = 13.sp,
                                color = StuMartTextGray
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(currentOrdersList, key = { it.id ?: it.hashCode() }) { order ->
                            val post = posts.find { it.id == order.postId }
                            val submittedReview = order.id?.let { buyerReviewsByOrder[it] }
                            OrderItemCard(
                                order = order,
                                post = post,
                                isSellerView = selectedTab == OrderTab.Selling,
                                submittedReview = submittedReview,
                                onConfirmReceivedMoney = {
                                    if (order.id != null && !currentUserId.isNullOrBlank()) {
                                        coroutineScope.launch {
                                            val res = OrderRepository.updateOrderStatus(order.id, "COMPLETED", order.postId)
                                            res.onSuccess {
                                                Toast.makeText(context, "Đã xác nhận nhận tiền! Bài đăng đã được đổi thành ĐÃ BÁN (SOLD).", Toast.LENGTH_LONG).show()
                                                OrderRepository.fetchOrdersForSeller(currentUserId)
                                            }.onFailure { err ->
                                                Toast.makeText(context, "Lỗi: ${err.message}", Toast.LENGTH_LONG).show()
                                            }
                                        }
                                    }
                                },
                                onConfirmPaidTransferred = {
                                    if (order.id != null && !currentUserId.isNullOrBlank()) {
                                        coroutineScope.launch {
                                            val res = OrderRepository.updateOrderStatus(order.id, "PAID_WAITING_CONFIRM")
                                            res.onSuccess {
                                                Toast.makeText(context, "Đã cập nhật trạng thái đã chuyển khoản!", Toast.LENGTH_LONG).show()
                                                OrderRepository.fetchOrdersForBuyer(currentUserId)
                                            }.onFailure { err ->
                                                Toast.makeText(context, "Lỗi: ${err.message}", Toast.LENGTH_LONG).show()
                                            }
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OrderItemCard(
    order: Order,
    post: Post?,
    isSellerView: Boolean,
    submittedReview: Review? = null,
    onConfirmReceivedMoney: () -> Unit,
    onConfirmPaidTransferred: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var showUnboxingDialog by remember { mutableStateOf(false) }
    var unboxedRarity by remember { mutableStateOf(order.mysteryRarityLabel ?: "") }

    var showReviewDialog by remember { mutableStateOf(false) }
    var ratingStars by remember { mutableStateOf(5) }
    var reviewComment by remember { mutableStateOf("") }
    var isSubmittingReview by remember { mutableStateOf(false) }

    val formattedPrice = remember(order.amount) {
        val amt = order.amount ?: 0L
        "%,d đ".format(amt).replace(',', '.')
    }

    val isMysteryBox = remember(post) {
        post?.listingType == "MYSTERY_BOX" || post?.type == "Túi mù"
    }

    val (statusLabel, statusBg, statusColor) = remember(order.status) {
        when (order.status) {
            "PAID_WAITING_CONFIRM" -> Triple("Đã CK - Đang chờ xác nhận", StuMartYellow.copy(alpha = 0.2f), StuMartOrange)
            "COMPLETED" -> Triple("Hoàn thành (Đã nhận tiền)", StuMartGreenContainer, StuMartGreen)
            else -> Triple("Đang chờ thanh toán (COD/QR)", Color(0xFFE5E7EB), StuMartTextGray)
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (order.paymentMethod == "VIETQR") StuMartGreenContainer else StuMartCream)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (order.paymentMethod == "VIETQR") "💳 VietQR" else "💵 COD (Tiền mặt)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (order.paymentMethod == "VIETQR") StuMartGreen else StuMartOrange
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(statusBg)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = statusLabel,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = statusColor
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Tên sản phẩm / Túi Mù
            val displayTitle = if (isMysteryBox && (order.isMysteryOpened == true)) {
                "🎁 [Xé Túi Mù] ${post?.secretTitle ?: post?.title}"
            } else {
                post?.title ?: "Sản phẩm StuMart #${order.postId}"
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = displayTitle,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = StuMartTextDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = formattedPrice,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = StuMartGreen
                )
            }

            // Xử lý riêng cho Túi Mù
            if (isMysteryBox) {
                Spacer(modifier = Modifier.height(10.dp))
                if (order.isMysteryOpened == true) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFF3E5F5),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("✨ Phẩm cấp:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF7B1FA2))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(order.mysteryRarityLabel ?: "CỰC PHẨM 🔥", fontSize = 13.sp, fontWeight = FontWeight.Black, color = Color(0xFF8E24AA))
                        }
                    }
                } else if (!isSellerView) {
                    Button(
                        onClick = {
                            if (order.id != null && order.buyerId != null) {
                                coroutineScope.launch {
                                    val res = OrderRepository.openMysteryBox(order.id, order.buyerId)
                                    res.onSuccess { rarity ->
                                        unboxedRarity = rarity
                                        showUnboxingDialog = true
                                    }.onFailure { err ->
                                        Toast.makeText(context, "Lỗi xé túi mù: ${err.message}", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8E24AA)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("🎁 Bấm để Xé Túi Mù Bí Ẩn!", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Mục Đánh giá người bán cho Đơn mua đã hoàn thành
            if (!isSellerView && order.status == "COMPLETED") {
                if (submittedReview != null) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, StuMartGreen.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
                        shape = RoundedCornerShape(12.dp),
                        color = StuMartGreenContainer
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "Đã đánh giá",
                                        tint = StuMartGreen,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Đã đánh giá",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = StuMartGreen
                                    )
                                }
                                Text(
                                    text = "${submittedReview.rating}/5 ⭐",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = StuMartTextDark
                                )
                            }
                            if (!submittedReview.comment.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "\"${submittedReview.comment}\"",
                                    fontSize = 12.sp,
                                    color = StuMartTextGray,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                } else {
                    Button(
                        onClick = { showReviewDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StuMartYellow),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("⭐ Đánh giá người bán", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = StuMartTextDark)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (isSellerView && order.status == "PAID_WAITING_CONFIRM") {
                Button(
                    onClick = onConfirmReceivedMoney,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StuMartGreen),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Xác nhận đã nhận tiền", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }

            if (!isSellerView && order.paymentMethod == "VIETQR" && order.status == "PENDING") {
                OutlinedButton(
                    onClick = onConfirmPaidTransferred,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, StuMartGreen),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = StuMartGreen)
                ) {
                    Text("Tôi đã chuyển khoản", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showUnboxingDialog) {
        AlertDialog(
            onDismissRequest = { showUnboxingDialog = false },
            title = { Text("🎉 CHÚC MỪNG BẠN!", fontWeight = FontWeight.Black, color = Color(0xFF8E24AA)) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("🎁✨", fontSize = 54.sp)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Món đồ bí ẩn của bạn là:", fontSize = 13.sp, color = StuMartTextGray)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(post?.secretTitle ?: post?.title ?: "Món đồ xịn xò", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = StuMartTextDark)
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFF3E5F5)
                    ) {
                        Text(unboxedRarity, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), fontWeight = FontWeight.Black, color = Color(0xFF7B1FA2), fontSize = 14.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showUnboxingDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8E24AA))
                ) {
                    Text("Tuyệt vời!", fontWeight = FontWeight.Bold)
                }
            },
            containerColor = Color.White,
            shape = RoundedCornerShape(20.dp)
        )
    }

    if (showReviewDialog) {
        AlertDialog(
            onDismissRequest = { showReviewDialog = false },
            title = { Text("⭐ Đánh giá người bán", fontWeight = FontWeight.Bold, color = StuMartGreen) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Bạn đánh giá trải nghiệm mua hàng thế nào?", fontSize = 13.sp, color = StuMartTextGray)
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (1..5).forEach { star ->
                            Text(
                                text = if (star <= ratingStars) "⭐" else "☆",
                                fontSize = 32.sp,
                                modifier = Modifier.clickable { ratingStars = star }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedTextField(
                        value = reviewComment,
                        onValueChange = { reviewComment = it },
                        placeholder = { Text("Nhập nhận xét về người bán...") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = StuMartGreen)
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !isSubmittingReview,
                    onClick = {
                        if (order.id != null && order.buyerId != null && order.sellerId != null) {
                            isSubmittingReview = true
                            coroutineScope.launch {
                                try {
                                    ReviewRepository.submitReview(
                                        orderId = order.id,
                                        buyerId = order.buyerId,
                                        sellerId = order.sellerId,
                                        rating = ratingStars,
                                        comment = reviewComment.trim(),
                                        context = context
                                    )
                                    showReviewDialog = false
                                    Toast.makeText(context, "Đã gửi đánh giá thành công! Cảm ơn bạn.", Toast.LENGTH_LONG).show()
                                } finally {
                                    isSubmittingReview = false
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StuMartGreen)
                ) {
                    Text(if (isSubmittingReview) "Đang gửi..." else "Gửi đánh giá", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isSubmittingReview,
                    onClick = { showReviewDialog = false }
                ) { Text("Hủy", color = Color.Gray) }
            },
            containerColor = Color.White,
            shape = RoundedCornerShape(20.dp)
        )
    }
}
