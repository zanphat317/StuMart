package com.example.stumart.ui.screens.payment

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.stumart.data.repository.ChatRepository
import com.example.stumart.data.repository.OrderRepository
import com.example.stumart.data.repository.ProfileRepository
import com.example.stumart.data.supabase.Order
import com.example.stumart.data.supabase.Post
import com.example.stumart.data.supabase.SupabaseClient
import com.example.stumart.data.supabase.UserProfile
import com.example.stumart.ui.theme.*
import io.github.jan.supabase.gotrue.auth
import kotlinx.coroutines.launch
import java.net.URLEncoder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentScreen(
    post: Post,
    onBackClick: () -> Unit,
    onPaymentSuccess: (Order) -> Unit,
    onNavigateToChat: (Post) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val currentUserId = remember { SupabaseClient.client.auth.currentUserOrNull()?.id }

    var sellerProfile by remember { mutableStateOf<UserProfile?>(null) }
    var isFetchingSellerProfile by remember { mutableStateOf(true) }
    var isSubmitting by remember { mutableStateOf(false) }

    BackHandler { onBackClick() }

    // Fetch seller bank profile
    LaunchedEffect(post.userId) {
        if (!post.userId.isNullOrBlank()) {
            sellerProfile = ProfileRepository.getProfile(post.userId)
        }
        isFetchingSellerProfile = false
    }

    val amountLong = remember(post.price) { post.price.toLong() }
    val formattedPrice = remember(post.price) {
        "%,d đ".format(post.price.toInt()).replace(',', '.')
    }

    val hasBankInfo = remember(sellerProfile) {
        !sellerProfile?.bankId.isNullOrBlank() && !sellerProfile?.accountNo.isNullOrBlank()
    }

    val orderCode = remember(post.id) {
        "STUMART_${post.id ?: 0}_${(1000..9999).random()}"
    }

    // Dynamic VietQR URL format:
    // https://img.vietqr.io/image/{bankId}-{accountNo}-compact2.png?amount={amount}&addInfo={encodedOrderCode}&accountName={encodedAccountName}
    val vietQrUrl = remember(sellerProfile, post, amountLong, orderCode) {
        if (hasBankInfo) {
            val bankId = sellerProfile?.bankId?.trim() ?: ""
            val accountNo = sellerProfile?.accountNo?.trim() ?: ""
            val rawAccountName = sellerProfile?.accountName?.trim() ?: ""
            val encodedAccountName = try {
                URLEncoder.encode(rawAccountName, "UTF-8")
            } catch (e: Exception) {
                rawAccountName
            }
            val addInfoStr = "Thanh toan $orderCode"
            val encodedAddInfo = try {
                URLEncoder.encode(addInfoStr, "UTF-8")
            } catch (e: Exception) {
                addInfoStr
            }
            "https://img.vietqr.io/image/$bankId-$accountNo-compact2.png?amount=$amountLong&addInfo=$encodedAddInfo&accountName=$encodedAccountName"
        } else ""
    }

    fun copyToClipboard(label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText(label, text)
        clipboard.setPrimaryClip(clip)
        Toast.makeText(context, "Đã sao chép $label", Toast.LENGTH_SHORT).show()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Thanh toán đơn hàng",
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
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            // 1. Thẻ thông tin sản phẩm & Đơn hàng
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Thông tin giao dịch",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = StuMartTextDark
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = post.title,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = StuMartTextDark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Người bán: ${post.sellerName ?: "Sinh viên"}",
                                fontSize = 12.sp,
                                color = StuMartTextGray
                            )
                        }
                        Text(
                            text = formattedPrice,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = StuMartGreen
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 2. Nội dung VietQR động hoặc Thông báo COD
            if (isFetchingSellerProfile) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = StuMartGreen)
                }
            } else if (hasBankInfo) {
                // Hiển thị mã QR VietQR động
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(16.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.QrCode2,
                                contentDescription = null,
                                tint = StuMartGreen,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Mã VietQR Chuyển Khoản Động",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = StuMartGreen
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Mở app ngân hàng bất kỳ để quét mã hoặc chuyển theo thông tin dưới đây",
                            fontSize = 12.sp,
                            color = StuMartTextGray,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        // Ảnh mã QR VietQR
                        Box(
                            modifier = Modifier
                                .size(240.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White)
                                .border(1.5.dp, StuMartGreen.copy(alpha = 0.3f), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(vietQrUrl)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = "Mã QR chuyển khoản VietQR",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Fit
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Chi tiết ngân hàng & Nút Copy
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(StuMartLightBackground)
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BankInfoRow(
                                label = "Ngân hàng",
                                value = sellerProfile?.bankId ?: "",
                                onCopy = { copyToClipboard("Ngân hàng", sellerProfile?.bankId ?: "") }
                            )
                            BankInfoRow(
                                label = "Số tài khoản",
                                value = sellerProfile?.accountNo ?: "",
                                onCopy = { copyToClipboard("Số tài khoản", sellerProfile?.accountNo ?: "") }
                            )
                            BankInfoRow(
                                label = "Chủ tài khoản",
                                value = sellerProfile?.accountName ?: "",
                                onCopy = { copyToClipboard("Tên tài khoản", sellerProfile?.accountName ?: "") }
                            )
                            BankInfoRow(
                                label = "Số tiền",
                                value = formattedPrice,
                                onCopy = { copyToClipboard("Số tiền", amountLong.toString()) }
                            )
                            BankInfoRow(
                                label = "Nội dung CK",
                                value = "Thanh toan $orderCode",
                                onCopy = { copyToClipboard("Nội dung chuyển khoản", "Thanh toan $orderCode") }
                            )
                        }
                    }
                }
            } else {
                // Người bán chưa cài tài khoản ngân hàng -> gợi ý COD
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = StuMartCream),
                    shape = RoundedCornerShape(16.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, StuMartOrange.copy(alpha = 0.4f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = null,
                                tint = StuMartOrange,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Người bán chưa cài đặt ngân hàng",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = StuMartOrange
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Người bán chưa cập nhật số tài khoản nhận tiền trên StuMart. Vui lòng chọn phương thức Giao dịch trực tiếp (COD) để hẹn gặp và thanh toán tiền mặt trực tiếp tại trường.",
                            fontSize = 13.sp,
                            color = StuMartTextDark,
                            lineHeight = 18.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // 3. Nút hành động
            if (hasBankInfo) {
                // Nút "Tôi đã chuyển khoản"
                Button(
                    onClick = {
                        if (currentUserId == null) {
                            Toast.makeText(context, "Vui lòng đăng nhập để thực hiện thanh toán!", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        isSubmitting = true
                        coroutineScope.launch {
                            val newOrder = Order(
                                postId = post.id,
                                buyerId = currentUserId,
                                sellerId = post.userId,
                                amount = amountLong,
                                paymentMethod = "VIETQR",
                                status = "PAID_WAITING_CONFIRM"
                            )
                            val result = OrderRepository.createOrder(newOrder)
                            result.onSuccess { createdOrder ->
                                isSubmitting = false
                                Toast.makeText(context, "Đã gửi xác nhận chuyển khoản! Đang chờ người bán kiểm tra.", Toast.LENGTH_LONG).show()

                                // Tự động gửi 1 tin nhắn hệ thống SYSTEM vào phòng chat
                                if (post.id != null && post.userId != null) {
                                    val convRes = ChatRepository.getOrCreateConversation(post.id, currentUserId, post.userId)
                                    convRes.onSuccess { conv ->
                                        if (conv.id != null) {
                                            ChatRepository.sendMessage(
                                                conversationId = conv.id,
                                                senderId = currentUserId,
                                                content = "💳 Thông báo hệ thống: Người mua đã chuyển khoản VietQR và gửi yêu cầu xác nhận cho bài đăng '${post.title}'.",
                                                messageType = "SYSTEM"
                                            )
                                        }
                                    }
                                }

                                onPaymentSuccess(createdOrder)
                            }.onFailure { err ->
                                isSubmitting = false
                                Toast.makeText(context, "Lỗi tạo đơn hàng: ${err.message}", Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StuMartGreen),
                    shape = RoundedCornerShape(14.dp),
                    enabled = !isSubmitting
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                    } else {
                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Tôi đã chuyển khoản", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }

            // Nút "Giao dịch trực tiếp (COD)"
            OutlinedButton(
                onClick = {
                    if (currentUserId == null) {
                        Toast.makeText(context, "Vui lòng đăng nhập để thực hiện tạo đơn!", Toast.LENGTH_SHORT).show()
                        return@OutlinedButton
                    }
                    isSubmitting = true
                    coroutineScope.launch {
                        val newOrder = Order(
                            postId = post.id,
                            buyerId = currentUserId,
                            sellerId = post.userId,
                            amount = amountLong,
                            paymentMethod = "COD",
                            status = "PENDING"
                        )
                        val result = OrderRepository.createOrder(newOrder)
                        result.onSuccess { createdOrder ->
                            isSubmitting = false
                            Toast.makeText(context, "Đã tạo đơn COD thành công! Chuyển sang nhắn tin với người bán.", Toast.LENGTH_LONG).show()

                            // Tự động gửi 1 tin nhắn hệ thống SYSTEM vào phòng chat
                            if (post.id != null && post.userId != null) {
                                val convRes = ChatRepository.getOrCreateConversation(post.id, currentUserId, post.userId)
                                convRes.onSuccess { conv ->
                                    if (conv.id != null) {
                                        ChatRepository.sendMessage(
                                            conversationId = conv.id,
                                            senderId = currentUserId,
                                            content = "💵 Thông báo hệ thống: Người mua đã chọn Giao dịch trực tiếp (COD) cho bài đăng '${post.title}'.",
                                            messageType = "SYSTEM"
                                        )
                                    }
                                }
                            }

                            onNavigateToChat(post)
                        }.onFailure { err ->
                            isSubmitting = false
                            Toast.makeText(context, "Lỗi tạo đơn COD: ${err.message}", Toast.LENGTH_LONG).show()
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                border = androidx.compose.foundation.BorderStroke(1.5.dp, StuMartGreen),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = StuMartGreen),
                enabled = !isSubmitting
            ) {
                Text(
                    text = "Giao dịch trực tiếp (COD)",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun BankInfoRow(
    label: String,
    value: String,
    onCopy: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, fontSize = 12.sp, color = StuMartTextGray)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = value,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = StuMartTextDark
            )
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Default.ContentCopy,
                contentDescription = "Copy $label",
                tint = StuMartGreen,
                modifier = Modifier
                    .size(16.dp)
                    .clickable { onCopy() }
            )
        }
    }
}
