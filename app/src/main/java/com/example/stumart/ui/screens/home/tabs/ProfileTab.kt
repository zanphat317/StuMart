package com.example.stumart.ui.screens.home.tabs

import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.PhotoCamera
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.stumart.data.repository.OrderRepository
import com.example.stumart.data.repository.PostRepository
import com.example.stumart.data.repository.ProfileRepository
import com.example.stumart.data.repository.ReviewRepository
import com.example.stumart.data.supabase.Post
import com.example.stumart.data.supabase.SupabaseClient
import com.example.stumart.data.supabase.UserProfile
import com.example.stumart.ui.theme.*
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.launch

@Composable
fun ProfileTab(
    userName: String,
    userUniversity: String,
    isAdmin: Boolean = false,
    onProfileChange: (name: String, university: String) -> Unit = { _, _ -> },
    onPostClick: (Post) -> Unit = {},
    onEditPostClick: (Post) -> Unit = {},
    onNewPostClick: () -> Unit = {},
    onOpenOrders: () -> Unit = {},
    onOpenAdminUsers: () -> Unit = {},
    onLogout: () -> Unit = {}
) {
    var showEditProfileDialog by remember { mutableStateOf(false) }
    val posts by PostRepository.posts.collectAsState()
    val buyerOrders by OrderRepository.buyerOrders.collectAsState()
    val sellerOrders by OrderRepository.sellerOrders.collectAsState()

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val currentUserId = remember { SupabaseClient.client.auth.currentUserOrNull()?.id }
    var currentProfileState by remember { mutableStateOf<UserProfile?>(null) }
    var isUploadingAvatar by remember { mutableStateOf(false) }
    var sellerRatingPair by remember { mutableStateOf(Pair(5.0, 0)) }

    // Tải thông tin hồ sơ, đánh giá sao & đơn hàng của user hiện tại
    LaunchedEffect(currentUserId) {
        if (!currentUserId.isNullOrBlank()) {
            currentProfileState = ProfileRepository.getProfile(currentUserId)
            sellerRatingPair = ReviewRepository.getSellerAverageRating(currentUserId)
            OrderRepository.fetchOrdersForSeller(currentUserId)
            OrderRepository.fetchOrdersForBuyer(currentUserId)
        }
    }

    val myPosts = remember(posts, currentUserId, userName) {
        if (!currentUserId.isNullOrBlank()) {
            posts.filter { it.userId == currentUserId }
        } else {
            posts.filter { it.userId == null || it.sellerName == userName }
        }
    }

    val soldCount = remember(sellerOrders, myPosts) {
        val completedSales = sellerOrders.count { it.status == "COMPLETED" }
        val soldPosts = myPosts.count { it.status == "SOLD" }
        maxOf(completedSales, soldPosts)
    }

    val boughtCount = remember(buyerOrders) {
        buyerOrders.count { it.status == "COMPLETED" }.let { if (it == 0) buyerOrders.size else it }
    }

    // Launcher mở thư viện ảnh chọn ảnh đại diện
    val avatarPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
        onResult = { uri: Uri? ->
            if (uri != null && !currentUserId.isNullOrBlank()) {
                isUploadingAvatar = true
                coroutineScope.launch {
                    try {
                        val inputStream = context.contentResolver.openInputStream(uri)
                        val bytes = inputStream?.use { it.readBytes() }
                        if (bytes != null) {
                            val uploadResult = ProfileRepository.uploadAvatar(bytes, currentUserId)
                            uploadResult.onSuccess { avatarUrl ->
                                val existing = currentProfileState ?: UserProfile(id = currentUserId, fullName = userName, university = userUniversity)
                                val updated = existing.copy(avatarUrl = avatarUrl)
                                ProfileRepository.updateProfile(updated)
                                currentProfileState = updated
                                Toast.makeText(context, "Cập nhật ảnh đại diện thành công!", Toast.LENGTH_SHORT).show()
                            }.onFailure { err ->
                                Toast.makeText(context, "Lỗi upload ảnh: ${err.message}", Toast.LENGTH_SHORT).show()
                            }
                        }
                    } catch (e: Exception) {
                        Log.e("PROFILE_TAB", "Lỗi chọn ảnh đại diện: ${e.message}", e)
                        Toast.makeText(context, "Lỗi đọc tệp ảnh", Toast.LENGTH_SHORT).show()
                    } finally {
                        isUploadingAvatar = false
                    }
                }
            }
        }
    )

    if (showEditProfileDialog) {
        EditProfileDialog(
            currentName = userName,
            currentUniversity = userUniversity,
            onDismiss = { showEditProfileDialog = false },
            onSave = { newName, newUni, newStudentId, newPhone, newBankId, newAccountNo, newAccountName ->
                coroutineScope.launch {
                    try {
                        val currentUser = SupabaseClient.client.auth.currentUserOrNull()
                        if (currentUser != null) {
                            val existingProfile = ProfileRepository.currentProfile.value
                            val updatedProfile = UserProfile(
                                id = currentUser.id,
                                email = currentUser.email,
                                fullName = newName,
                                studentId = newStudentId,
                                university = newUni,
                                phone = newPhone,
                                bankId = newBankId,
                                accountNo = newAccountNo,
                                accountName = newAccountName,
                                role = existingProfile?.role ?: "USER",
                                isBanned = existingProfile?.isBanned ?: false
                            )
                            ProfileRepository.updateProfile(updatedProfile)
                            PostRepository.updateSellerInfoForUser(currentUser.id, newName, newUni)
                            currentProfileState = updatedProfile
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                    onProfileChange(newName, newUni)
                    Toast.makeText(context, "Cập nhật hồ sơ cá nhân thành công!", Toast.LENGTH_SHORT).show()
                    showEditProfileDialog = false
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StuMartLightBackground)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 100.dp)
        ) {
            // Header
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            color = StuMartGreen,
                            shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)
                        )
                        .padding(top = 48.dp, start = 16.dp, end = 16.dp, bottom = 72.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Cá nhân", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("👤", fontSize = 24.sp)
                        }

                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.2f))
                                .clickable { showEditProfileDialog = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }

            // 1. Thẻ thông tin cá nhân
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .offset(y = (-40).dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box {
                                Box(
                                    modifier = Modifier
                                        .size(68.dp)
                                        .clip(CircleShape)
                                        .background(StuMartYellow.copy(alpha = 0.3f))
                                        .border(2.dp, StuMartYellow, CircleShape)
                                        .clickable { avatarPickerLauncher.launch("image/*") },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isUploadingAvatar) {
                                        CircularProgressIndicator(color = StuMartGreen, modifier = Modifier.size(28.dp))
                                    } else if (!currentProfileState?.avatarUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = ImageRequest.Builder(context)
                                                .data(currentProfileState?.avatarUrl)
                                                .crossfade(true)
                                                .build(),
                                            contentDescription = "Avatar",
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop
                                        )
                                    } else {
                                        Text(
                                            text = userName.firstOrNull()?.uppercase() ?: "🦆",
                                            fontSize = 24.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = StuMartTextDark
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(StuMartYellow)
                                        .border(1.5.dp, Color.White, CircleShape)
                                        .clickable { avatarPickerLauncher.launch("image/*") },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.PhotoCamera,
                                        contentDescription = "Đổi ảnh đại diện",
                                        tint = StuMartTextDark,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                            
                            Spacer(modifier = Modifier.width(16.dp))
                            
                            Column(modifier = Modifier.weight(1f)) {
                                Text(userName, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = StuMartTextDark)
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(userUniversity, fontSize = 12.sp, color = StuMartTextGray, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("⭐", fontSize = 12.sp)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "%.1f (%d đánh giá)".format(sellerRatingPair.first, sellerRatingPair.second),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = StuMartTextDark
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            StatBox(icon = "📦", number = "$soldCount", label = "Đã bán")
                            StatBox(icon = "🛒", number = "$boughtCount", label = "Đã mua")
                        }
                    }
                }
            }

            // 2. Quản lý Đơn hàng & Quản trị
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp).offset(y = (-40).dp)) {
                    Card(
                        onClick = onOpenOrders,
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        shape = RoundedCornerShape(16.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.ReceiptLong,
                                    contentDescription = null,
                                    tint = StuMartGreen,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Quản lý đơn hàng (VietQR & COD)",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = StuMartTextDark
                                    )
                                    Text(
                                        text = "Xem danh sách đơn mua, đơn bán & đánh giá sao",
                                        fontSize = 12.sp,
                                        color = StuMartTextGray
                                    )
                                }
                            }
                            Text("➔", color = StuMartGreen, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                    }

                    if (isAdmin) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Card(
                            onClick = onOpenAdminUsers,
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            shape = RoundedCornerShape(16.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AdminPanelSettings,
                                        contentDescription = null,
                                        tint = StuMartGreen,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = "🛡️ Quản trị người dùng & Báo cáo",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = StuMartTextDark
                                        )
                                        Text(
                                            text = "Quản lý sinh viên, khóa tài khoản & xử lý báo cáo",
                                            fontSize = 12.sp,
                                            color = StuMartTextGray
                                        )
                                    }
                                }
                                Text("➔", color = StuMartGreen, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            }
                        }
                    }
                }
            }

            // 3. Tin đăng của tôi
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp).offset(y = (-40).dp)) {
                    Spacer(modifier = Modifier.height(24.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("📋", fontSize = 20.sp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Tin đăng của tôi (${myPosts.size})", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = StuMartTextDark)
                        }
                        
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(StuMartGreen)
                                .clickable { onNewPostClick() }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("+ Đăng mới", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

            // 4. Lưới sản phẩm (Tin đăng của tôi)
            val chunkedProducts = myPosts.chunked(2)
            
            items(chunkedProducts.size) { rowIndex ->
                val rowItems = chunkedProducts[rowIndex]
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).offset(y = (-40).dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    for (post in rowItems) {
                        Box(modifier = Modifier.weight(1f)) {
                            MyProductCard(
                                post = post,
                                onClick = { onPostClick(post) },
                                onEditClick = { onEditPostClick(post) }
                            )
                        }
                    }
                    if (rowItems.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            // 5. Nút Đăng xuất
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp).offset(y = (-40).dp)) {
                    Spacer(modifier = Modifier.height(32.dp))
                    Button(
                        onClick = onLogout,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE53935)),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("Đăng xuất", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
fun StatBox(icon: String, number: String, label: String) {
    Box(
        modifier = Modifier
            .width(130.dp)
            .height(80.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(StuMartLightBackground),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(icon, fontSize = 20.sp)
            Text(number, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = StuMartGreen)
            Text(label, fontSize = 12.sp, color = StuMartTextGray)
        }
    }
}

@Composable
fun MyProductCard(
    post: Post,
    onClick: () -> Unit = {},
    onEditClick: () -> Unit = {}
) {
    val formattedPrice = if (post.price >= 1000000) "${post.price / 1000000} triệu đ" else "${post.price.toInt()}đ"

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp)
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp)
                    .background(Color(0xFFFFF9E6)),
                contentAlignment = Alignment.Center
            ) {
                if (!post.imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = post.imageUrl,
                        contentDescription = post.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Text("🦆", fontSize = 36.sp)
                }
            }
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = post.title,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = StuMartTextDark,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = formattedPrice,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = StuMartGreen
                )
                Spacer(modifier = Modifier.weight(1f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("🏷️ ${post.type}", fontSize = 10.sp, color = StuMartTextGray)
                    Surface(
                        onClick = onEditClick,
                        shape = RoundedCornerShape(8.dp),
                        color = StuMartGreenContainer,
                        modifier = Modifier.height(26.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("✏️ Sửa", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = StuMartGreen)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileDialog(
    currentName: String,
    currentUniversity: String,
    onDismiss: () -> Unit,
    onSave: (name: String, university: String, studentId: String, phone: String, bankId: String?, accountNo: String?, accountName: String?) -> Unit
) {
    var fullName by remember { mutableStateOf(currentName) }
    var university by remember { mutableStateOf(currentUniversity) }
    var studentId by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var bankId by remember { mutableStateOf("") }
    var accountNo by remember { mutableStateOf("") }
    var accountName by remember { mutableStateOf("") }

    var expandedUni by remember { mutableStateOf(false) }
    var expandedBank by remember { mutableStateOf(false) }

    val context = LocalContext.current

    val universities = listOf(
        "ĐH Bách Khoa TP.HCM (ĐHQG-HCM)",
        "ĐH Khoa học Tự nhiên TP.HCM (ĐHQG-HCM)",
        "Trường Đại học Công nghệ Thông tin (ĐHQG-HCM)",
        "ĐH Khoa học Xã hội và Nhân văn TP.HCM (ĐHQG-HCM)",
        "ĐH Kinh tế - Luật TP.HCM (ĐHQG-HCM)",
        "Trường Đại học Quốc tế (ĐHQG-HCM)",
        "ĐH An Giang (ĐHQG-HCM)"
    )

    val popularBanks = listOf(
        "MB" to "MBBank (Ngân hàng Quân Đội)",
        "VCB" to "Vietcombank",
        "TCB" to "Techcombank",
        "ACB" to "ACB (Ngân hàng Á Châu)",
        "BIDV" to "BIDV",
        "VPB" to "VPBank",
        "TPB" to "TPBank",
        "CTG" to "VietinBank",
        "VAB" to "VietABank"
    )

    // Tự động tải hồ sơ cá nhân hiện tại từ Supabase nếu có
    LaunchedEffect(Unit) {
        try {
            val currentUser = SupabaseClient.client.auth.currentUserOrNull()
            if (currentUser != null) {
                val profile = SupabaseClient.client.postgrest["profiles"]
                    .select { filter { eq("id", currentUser.id) } }
                    .decodeSingleOrNull<UserProfile>()
                if (profile != null) {
                    if (!profile.fullName.isNullOrBlank()) fullName = profile.fullName
                    if (!profile.university.isNullOrBlank()) university = profile.university
                    if (!profile.studentId.isNullOrBlank()) studentId = profile.studentId
                    if (!profile.phone.isNullOrBlank()) phone = profile.phone
                    if (!profile.bankId.isNullOrBlank()) bankId = profile.bankId
                    if (!profile.accountNo.isNullOrBlank()) accountNo = profile.accountNo
                    if (!profile.accountName.isNullOrBlank()) accountName = profile.accountName
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color.White,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
            ) {
                // 1. Header (Cố định ở trên)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("⚙️", fontSize = 20.sp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "Chỉnh sửa trang cá nhân", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = StuMartGreen)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = "Cập nhật thông tin sinh viên & Tài khoản ngân hàng nhận thanh toán VietQR", fontSize = 12.sp, color = StuMartTextGray)

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = Color(0xFFE5E7EB), thickness = 1.dp)
                Spacer(modifier = Modifier.height(12.dp))

                // 2. Nội dung cuộn ở giữa (Scrollable Fields)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                ) {
                    // SECTION 1: Thông tin sinh viên
                    Text(text = "THÔNG TIN SINH VIÊN", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = StuMartGreen)
                    Spacer(modifier = Modifier.height(8.dp))

                    Text(text = "Họ và tên", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = StuMartTextDark)
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        placeholder = { Text("Nhập họ và tên sinh viên") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = StuMartGreen)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(text = "Trường đại học / Khu vực", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = StuMartTextDark)
                    Spacer(modifier = Modifier.height(4.dp))
                    ExposedDropdownMenuBox(
                        expanded = expandedUni,
                        onExpandedChange = { expandedUni = !expandedUni }
                    ) {
                        OutlinedTextField(
                            value = university,
                            onValueChange = { university = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(),
                            readOnly = false,
                            placeholder = { Text("Chọn hoặc nhập trường") },
                            shape = RoundedCornerShape(12.dp),
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedUni) },
                            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(focusedBorderColor = StuMartGreen)
                        )
                        ExposedDropdownMenu(
                            expanded = expandedUni,
                            onDismissRequest = { expandedUni = false },
                            modifier = Modifier.heightIn(max = 200.dp)
                        ) {
                            val filteredList = if (university.isBlank()) universities else universities.filter { it.contains(university, ignoreCase = true) }
                            filteredList.forEach { selectionOption ->
                                DropdownMenuItem(
                                    text = { Text(selectionOption) },
                                    onClick = {
                                        university = selectionOption
                                        expandedUni = false
                                    }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = "MSSV", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = StuMartTextDark)
                            Spacer(modifier = Modifier.height(4.dp))
                            OutlinedTextField(
                                value = studentId,
                                onValueChange = { studentId = it },
                                placeholder = { Text("20216001") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = StuMartGreen)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = "Số điện thoại", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = StuMartTextDark)
                            Spacer(modifier = Modifier.height(4.dp))
                            OutlinedTextField(
                                value = phone,
                                onValueChange = { phone = it },
                                placeholder = { Text("0987654321") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = StuMartGreen)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Text(text = "TÀI KHOẢN NGÂN HÀNG (NHẬN VIETQR)", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = StuMartGreen)
                    Spacer(modifier = Modifier.height(8.dp))

                    Text(text = "Ngân hàng", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = StuMartTextDark)
                    Spacer(modifier = Modifier.height(4.dp))
                    ExposedDropdownMenuBox(
                        expanded = expandedBank,
                        onExpandedChange = { expandedBank = !expandedBank }
                    ) {
                        val selectedBankName = popularBanks.find { it.first == bankId }?.second ?: bankId
                        OutlinedTextField(
                            value = selectedBankName,
                            onValueChange = {},
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(),
                            readOnly = true,
                            placeholder = { Text("Chọn ngân hàng") },
                            shape = RoundedCornerShape(12.dp),
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedBank) },
                            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(focusedBorderColor = StuMartGreen)
                        )
                        ExposedDropdownMenu(
                            expanded = expandedBank,
                            onDismissRequest = { expandedBank = false },
                            modifier = Modifier.heightIn(max = 200.dp)
                        ) {
                            popularBanks.forEach { (code, name) ->
                                DropdownMenuItem(
                                    text = { Text(name) },
                                    onClick = {
                                        bankId = code
                                        expandedBank = false
                                    }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(text = "Số tài khoản", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = StuMartTextDark)
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = accountNo,
                        onValueChange = { accountNo = it },
                        placeholder = { Text("VD: 0123456789") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = StuMartGreen)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(text = "Chủ tài khoản (Không dấu)", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = StuMartTextDark)
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = accountName,
                        onValueChange = { accountName = it.uppercase() },
                        placeholder = { Text("VD: NGUYEN VAN A") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = StuMartGreen)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = Color(0xFFE53935).copy(alpha = 0.1f), thickness = 1.dp)
                Spacer(modifier = Modifier.height(12.dp))

                // 3. Buttons (Cố định ở dưới cùng)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color.Gray)
                    ) {
                        Text("Hủy", fontWeight = FontWeight.Bold, color = Color.Gray)
                    }

                    Button(
                        onClick = {
                            if (fullName.isBlank() || university.isBlank()) {
                                Toast.makeText(context, "Vui lòng nhập Họ tên và Trường học", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            onSave(
                                fullName.trim(),
                                university.trim(),
                                studentId.trim(),
                                phone.trim(),
                                bankId.trim().ifBlank { null },
                                accountNo.trim().ifBlank { null },
                                accountName.trim().uppercase().ifBlank { null }
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StuMartGreen),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Lưu thay đổi", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }
    }
}
