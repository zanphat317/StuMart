package com.example.stumart.ui.screens.home

import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.stumart.data.repository.PostRepository
import com.example.stumart.data.supabase.Post
import com.example.stumart.data.supabase.SupabaseClient
import com.example.stumart.data.supabase.UserProfile
import com.example.stumart.ui.theme.*
import com.example.stumart.util.ImageEmbeddingUtils
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.temporal.ChronoUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostBottomSheetContent(
    postToEdit: Post? = null,
    onDismiss: () -> Unit
) {
    var productName by remember(postToEdit) { mutableStateOf(postToEdit?.title ?: "") }
    var price by remember(postToEdit) {
        mutableStateOf(
            if (postToEdit != null) {
                if (postToEdit.price % 1.0 == 0.0) postToEdit.price.toLong().toString() else postToEdit.price.toString()
            } else ""
        )
    }
    var condition by remember(postToEdit) { mutableStateOf(postToEdit?.condition ?: "Mới") }
    var description by remember(postToEdit) { mutableStateOf(postToEdit?.description ?: "") }
    
    var selectedType by remember(postToEdit) { mutableStateOf(postToEdit?.type ?: "Bán thường") }
    var selectedCategory by remember(postToEdit) { mutableStateOf(postToEdit?.category ?: "Sách / Giáo trình") }
    var isLoading by remember { mutableStateOf(false) }

    // State cho 4 chế độ đặc biệt
    // 1. Flash Sale 24h
    var originalPriceText by remember(postToEdit) { mutableStateOf(postToEdit?.originalPrice?.toString() ?: "") }
    var salePriceText by remember(postToEdit) { mutableStateOf(postToEdit?.salePrice?.toString() ?: "") }

    // 2. Đấu giá
    var startingPriceText by remember(postToEdit) { mutableStateOf(postToEdit?.startingPrice?.toString() ?: "") }
    var bidStepText by remember(postToEdit) { mutableStateOf(postToEdit?.bidStep?.toString() ?: "5000") }
    var buyNowPriceText by remember(postToEdit) { mutableStateOf(postToEdit?.buyNowPrice?.toString() ?: "") }
    var auctionDays by remember { mutableStateOf("1") } // 1 ngày, 3 ngày, 5 ngày

    // 4. Túi mù
    var mysteryTier by remember(postToEdit) { mutableStateOf(postToEdit?.mysteryTier ?: "9K") }

    // Quản lý danh sách ảnh (Uris) & Ảnh đã có sẵn
    var imageUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var existingImageUrl by remember(postToEdit) { mutableStateOf(postToEdit?.imageUrl) }
    
    val multiplePhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents(),
        onResult = { uris -> imageUris = imageUris + uris }
    )

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.92f)
            .background(StuMartLightBackground)
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (postToEdit != null) "✏️" else "📦", fontSize = 24.sp)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (postToEdit != null) "Chỉnh sửa bài đăng" else "Đăng tin mới",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = StuMartTextDark
                )
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Default.Close, contentDescription = "Close", tint = StuMartTextGray)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Bộ chọn Loại gian hàng
        Text("Loại gian hàng", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = StuMartTextDark)
        Spacer(modifier = Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            item { PostTypeChip(icon = "🏷️", label = "Bán thường", isSelected = selectedType == "Bán thường", onClick = { selectedType = "Bán thường" }) }
            item { PostTypeChip(icon = "⚡", label = "Giá rẻ 24h", isSelected = selectedType == "Giá rẻ", onClick = { selectedType = "Giá rẻ" }) }
            item { PostTypeChip(icon = "🔨", label = "Đấu giá", isSelected = selectedType == "Đấu giá", onClick = { selectedType = "Đấu giá" }) }
            item { PostTypeChip(icon = "🎁", label = "Cho tặng 0đ", isSelected = selectedType == "Cho tặng", onClick = { selectedType = "Cho tặng" }) }
            item { PostTypeChip(icon = "❓", label = "Túi mù", isSelected = selectedType == "Túi mù", onClick = { selectedType = "Túi mù" }) }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Danh mục sản phẩm
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Danh mục sản phẩm", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = StuMartTextDark)
            Text(" *", color = Color.Red, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
        Spacer(modifier = Modifier.height(8.dp))
        val categoriesList = remember {
            listOf(
                Triple("📚", "Sách / Giáo trình", "Sách / Giáo trình"),
                Triple("💻", "Đồ điện tử", "Đồ điện tử"),
                Triple("👕", "Thời trang", "Thời trang"),
                Triple("🛋️", "Đồ dùng KTX", "Đồ dùng KTX"),
                Triple("🎮", "Giải trí", "Giải trí"),
                Triple("📦", "Khác", "Khác")
            )
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(categoriesList.size) { index ->
                val (icon, label, value) = categoriesList[index]
                CategoryChip(
                    icon = icon,
                    label = label,
                    isSelected = selectedCategory == value,
                    onClick = { selectedCategory = value }
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Ảnh sản phẩm
        Text(
            text = if (selectedType == "Túi mù") "Ảnh thực tế món đồ (Sẽ lưu bí ẩn)" else "Ảnh sản phẩm",
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = StuMartTextDark
        )
        Spacer(modifier = Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White)
                        .clickable { multiplePhotoPickerLauncher.launch("image/*") }
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        drawRoundRect(
                            color = StuMartGreen,
                            style = Stroke(
                                width = 3.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(15f, 15f), 0f)
                            ),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(16.dp.toPx())
                        )
                    }
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("+", fontSize = 24.sp, color = StuMartGreen, fontWeight = FontWeight.Bold)
                        Text("Thêm ảnh", fontSize = 10.sp, color = StuMartGreen, fontWeight = FontWeight.Medium)
                    }
                }
            }

            if (!existingImageUrl.isNullOrBlank() && imageUris.isEmpty()) {
                item {
                    SelectedExistingImageItem(
                        imageUrl = existingImageUrl!!,
                        onRemove = { existingImageUrl = null }
                    )
                }
            }

            items(imageUris.size) { index ->
                SelectedImageItem(
                    uri = imageUris[index],
                    onRemove = { imageUris = imageUris.toMutableList().apply { removeAt(index) } }
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Form điền tên sản phẩm
        Text(
            text = if (selectedType == "Túi mù") "Tên món đồ thực tế (Sẽ lưu ẩn)" else "Tên sản phẩm",
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = StuMartTextDark
        )
        Spacer(modifier = Modifier.height(4.dp))
        OutlinedTextField(
            value = productName,
            onValueChange = { productName = it },
            placeholder = { Text(if (selectedType == "Túi mù") "VD: Laptop Asus i7 cũ..." else "VD: Laptop Dell i5...") },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = Color.White,
                focusedContainerColor = Color.White,
                focusedBorderColor = StuMartGreen
            )
        )

        Spacer(modifier = Modifier.height(16.dp))

        // ================= BIẾN ĐỔI FORM THEO LOẠI GIAN HÀNG =================
        when (selectedType) {
            "Giá rẻ" -> {
                // Form 1: FLASH_SALE 24h
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = StuMartCream),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("⚡ Thiết lập GIÁ RẺ FLASH SALE 24H", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = StuMartOrange)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Giá gốc (đ)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(4.dp))
                                OutlinedTextField(
                                    value = originalPriceText,
                                    onValueChange = { originalPriceText = it },
                                    placeholder = { Text("100000") },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = StuMartOrange)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Giá rẻ 24h (đ)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(4.dp))
                                OutlinedTextField(
                                    value = salePriceText,
                                    onValueChange = { salePriceText = it },
                                    placeholder = { Text("75000") },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = StuMartOrange)
                                )
                            }
                        }

                        val orig = originalPriceText.toLongOrNull() ?: 0L
                        val sale = salePriceText.toLongOrNull() ?: 0L
                        if (orig > 0 && sale > 0 && sale < orig) {
                            val discountPct = ((orig - sale) * 100 / orig).toInt()
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("🔥 Giảm $discountPct% trong vòng 24 giờ kể từ khi đăng!", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = StuMartOrange)
                        }
                    }
                }
            }

            "Đấu giá" -> {
                // Form 2: AUCTION
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = StuMartGreenContainer),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("🔨 Thiết lập ĐẤU GIÁ TRỰC TUYẾN", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = StuMartGreen)
                        Spacer(modifier = Modifier.height(8.dp))

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Giá khởi điểm (đ)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(4.dp))
                                OutlinedTextField(
                                    value = startingPriceText,
                                    onValueChange = { startingPriceText = it },
                                    placeholder = { Text("20000") },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = StuMartGreen)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Giá mua ngay (tùy chọn)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(4.dp))
                                OutlinedTextField(
                                    value = buyNowPriceText,
                                    onValueChange = { buyNowPriceText = it },
                                    placeholder = { Text("100000") },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = StuMartGreen)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text("Bước giá tối thiểu (đ)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("5000", "10000", "20000").forEach { stepVal ->
                                FilterChip(
                                    selected = bidStepText == stepVal,
                                    onClick = { bidStepText = stepVal },
                                    label = { Text("+$stepVal đ", fontSize = 11.sp) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Text("Thời gian kết thúc đấu giá", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("1" to "1 Ngày", "2" to "2 Ngày", "3" to "3 Ngày").forEach { (days, label) ->
                                FilterChip(
                                    selected = auctionDays == days,
                                    onClick = { auctionDays = days },
                                    label = { Text(label, fontSize = 11.sp) }
                                )
                            }
                        }
                    }
                }
            }

            "Cho tặng" -> {
                // Form 3: GIVEAWAY 0đ
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StuMartGreenContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("🎁", fontSize = 24.sp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Sản phẩm sẽ được đăng miễn phí (0đ) ở Góc Cho Tặng sinh viên.", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = StuMartGreen)
                    }
                }
            }

            "Túi mù" -> {
                // Form 4: MYSTERY_BOX
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFF3E5F5)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("❓ Chọn Mức Giá Cố Định Túi Mù", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF7B1FA2))
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            FilterChip(
                                selected = mysteryTier == "9K",
                                onClick = { mysteryTier = "9K" },
                                label = { Text("Túi Mù 9.000đ (9K)", fontWeight = FontWeight.Bold) }
                            )
                            FilterChip(
                                selected = mysteryTier == "99K",
                                onClick = { mysteryTier = "99K" },
                                label = { Text("Túi Mù 99.000đ (99K)", fontWeight = FontWeight.Bold) }
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("💡 Tên và ảnh thực tế sẽ được giữ bí ẩn cho đến khi người mua nhận và bấm xé Túi Mù!", fontSize = 11.sp, color = Color(0xFF6A1B9A))
                    }
                }
            }

            else -> {
                // Form Bán thường (NORMAL)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Giá (đ)", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = StuMartTextDark)
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedTextField(
                            value = price,
                            onValueChange = { price = it },
                            placeholder = { Text("0") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = StuMartGreen)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Tình trạng", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = StuMartTextDark)
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedTextField(
                            value = condition,
                            onValueChange = { condition = it },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = StuMartGreen)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = if (selectedType == "Túi mù") "Mô tả gợi ý bí ẩn (không tiết lộ tên chính xác)" else "Mô tả",
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = StuMartTextDark
        )
        Spacer(modifier = Modifier.height(4.dp))
        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            placeholder = { Text(if (selectedType == "Túi mù") "VD: Món đồ phụ kiện máy tính siêu hời cho sinh viên..." else "Mô tả chi tiết tình trạng...") },
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = StuMartGreen)
        )

        Spacer(modifier = Modifier.height(28.dp))

        // Nút đăng tin
        Button(
            onClick = {
                if (productName.isBlank() || description.isBlank()) {
                    Toast.makeText(context, "Vui lòng nhập đầy đủ thông tin", Toast.LENGTH_SHORT).show()
                    return@Button
                }

                val listingType = when (selectedType) {
                    "Giá rẻ" -> "FLASH_SALE"
                    "Đấu giá" -> "AUCTION"
                    "Cho tặng" -> "GIVEAWAY"
                    "Túi mù" -> "MYSTERY_BOX"
                    else -> "NORMAL"
                }

                var computedPrice = 0.0
                var origPrice: Long? = null
                var sPrice: Long? = null
                var sEndTime: String? = null
                var startPrice: Long? = null
                var bStep: Long? = null
                var bNowPrice: Long? = null
                var aStartTime: String? = null
                var aEndTime: String? = null
                var secTitle: String? = null
                var mTier: String? = null

                when (listingType) {
                    "FLASH_SALE" -> {
                        origPrice = originalPriceText.toLongOrNull()
                        sPrice = salePriceText.toLongOrNull()
                        if (origPrice == null || sPrice == null || sPrice >= origPrice) {
                            Toast.makeText(context, "Giá rẻ 24h phải nhỏ hơn Giá gốc", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        computedPrice = sPrice.toDouble()
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                            sEndTime = Instant.now().plus(24, ChronoUnit.HOURS).toString()
                        }
                    }

                    "AUCTION" -> {
                        startPrice = startingPriceText.toLongOrNull()
                        if (startPrice == null || startPrice <= 0) {
                            Toast.makeText(context, "Vui lòng nhập Giá khởi điểm hợp lệ", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        bStep = bidStepText.toLongOrNull() ?: 5000L
                        bNowPrice = buyNowPriceText.toLongOrNull()
                        computedPrice = startPrice.toDouble()

                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                            val now = Instant.now()
                            aStartTime = now.toString()
                            val daysCount = auctionDays.toLongOrNull() ?: 1L
                            aEndTime = now.plus(daysCount, ChronoUnit.DAYS).toString()
                        }
                    }

                    "GIVEAWAY" -> {
                        computedPrice = 0.0
                    }

                    "MYSTERY_BOX" -> {
                        computedPrice = if (mysteryTier == "99K") 99000.0 else 9000.0
                        secTitle = productName
                        mTier = mysteryTier
                    }

                    else -> {
                        val pValue = price.toDoubleOrNull()
                        if (pValue == null) {
                            Toast.makeText(context, "Vui lòng nhập giá bán hợp lệ", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        computedPrice = pValue
                    }
                }

                isLoading = true
                coroutineScope.launch {
                    try {
                        val currentUser = SupabaseClient.client.auth.currentUserOrNull()
                        var sellerName = "Sinh viên"
                        var userLoc = "ĐH Bách Khoa TP.HCM"

                        if (currentUser != null) {
                            try {
                                val profile = SupabaseClient.client.postgrest["profiles"]
                                    .select { filter { eq("id", currentUser.id) } }
                                    .decodeSingleOrNull<UserProfile>()
                                if (profile != null) {
                                    if (!profile.fullName.isNullOrBlank()) sellerName = profile.fullName
                                    if (!profile.university.isNullOrBlank()) userLoc = profile.university
                                }
                            } catch (e: Exception) {
                                e.printStackTrace()
                            }
                        }

                        var uploadedImageUrl: String? = null
                        var computedEmbedding: String? = null

                        if (imageUris.isNotEmpty()) {
                            val selectedUri = imageUris.first()
                            computedEmbedding = ImageEmbeddingUtils.extractEmbeddingFromUri(context, selectedUri)
                                ?.let { ImageEmbeddingUtils.formatVectorForPgVector(it) }
                            try {
                                val bytes = context.contentResolver.openInputStream(selectedUri)?.use { it.readBytes() }
                                if (bytes != null) {
                                    val fileName = "post_${System.currentTimeMillis()}_${java.util.UUID.randomUUID().toString().take(8)}.jpg"
                                    val bucket = SupabaseClient.client.storage.from("post-image")
                                    bucket.upload(path = fileName, data = bytes, upsert = true)
                                    uploadedImageUrl = bucket.publicUrl(path = fileName)
                                }
                            } catch (e: Exception) {
                                Log.e("UPLOAD_IMAGE", "Loi upload anh: ${e.message}", e)
                            }
                        }

                        val finalImageUrl = uploadedImageUrl ?: existingImageUrl
                        val finalEmbedding = when {
                            computedEmbedding != null -> computedEmbedding
                            finalImageUrl != null -> postToEdit?.embedding
                            else -> null
                        }

                        val finalTitle = if (listingType == "MYSTERY_BOX") {
                            "Túi Mù Bí Ẩn - Tier $mysteryTier ❓"
                        } else productName

                        if (postToEdit != null) {
                            if (currentUser != null && !postToEdit.userId.isNullOrBlank() && postToEdit.userId != currentUser.id) {
                                Toast.makeText(context, "Bạn chỉ có thể chỉnh sửa bài đăng của chính mình!", Toast.LENGTH_LONG).show()
                                return@launch
                            }

                            val updatedPost = postToEdit.copy(
                                title = finalTitle,
                                type = selectedType,
                                price = computedPrice,
                                condition = condition,
                                description = description,
                                category = selectedCategory,
                                sellerName = sellerName,
                                location = userLoc,
                                imageUrl = finalImageUrl,
                                listingType = listingType,
                                originalPrice = origPrice,
                                salePrice = sPrice,
                                saleEndTime = sEndTime,
                                startingPrice = startPrice,
                                currentBid = startPrice,
                                bidStep = bStep,
                                buyNowPrice = bNowPrice,
                                auctionStartTime = aStartTime,
                                auctionEndTime = aEndTime,
                                secretTitle = secTitle,
                                secretImages = if (finalImageUrl != null) listOf(finalImageUrl) else null,
                                mysteryTier = mTier,
                                embedding = finalEmbedding
                            )
                            PostRepository.updatePost(updatedPost)
                            Toast.makeText(context, "Cập nhật bài đăng thành công!", Toast.LENGTH_SHORT).show()
                        } else {
                            val newPost = Post(
                                title = finalTitle,
                                type = selectedType,
                                price = computedPrice,
                                condition = condition,
                                description = description,
                                category = selectedCategory,
                                sellerName = sellerName,
                                location = userLoc,
                                imageUrl = finalImageUrl,
                                userId = currentUser?.id,
                                listingType = listingType,
                                originalPrice = origPrice,
                                salePrice = sPrice,
                                saleEndTime = sEndTime,
                                startingPrice = startPrice,
                                currentBid = startPrice,
                                bidStep = bStep,
                                buyNowPrice = bNowPrice,
                                auctionStartTime = aStartTime,
                                auctionEndTime = aEndTime,
                                secretTitle = secTitle,
                                secretImages = if (finalImageUrl != null) listOf(finalImageUrl) else null,
                                mysteryTier = mTier,
                                embedding = finalEmbedding
                            )
                            PostRepository.createPost(newPost)
                            Toast.makeText(context, "Đăng tin thành công!", Toast.LENGTH_SHORT).show()
                        }
                        
                        onDismiss()
                    } catch (e: Exception) {
                        Toast.makeText(context, "Lỗi kết nối: ${e.message}", Toast.LENGTH_LONG).show()
                    } finally {
                        isLoading = false
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            colors = ButtonDefaults.buttonColors(containerColor = StuMartGreen),
            shape = RoundedCornerShape(16.dp),
            enabled = !isLoading
        ) {
            if (isLoading) {
                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
            } else {
                Text(
                    text = if (postToEdit != null) "Cập nhật bài đăng" else "Đăng tin ngay",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }

        if (postToEdit != null && postToEdit.id != null) {
            var showDeleteDialog by remember { mutableStateOf(false) }

            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
                onClick = { showDeleteDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFFE53935)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFE53935))
            ) {
                Text("Xóa bài đăng", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }

            if (showDeleteDialog) {
                AlertDialog(
                    onDismissRequest = { showDeleteDialog = false },
                    title = { Text("Xác nhận xóa bài đăng", fontWeight = FontWeight.Bold, color = StuMartTextDark) },
                    text = { Text("Bạn có chắc chắn muốn xóa vĩnh viễn bài đăng \"${postToEdit.title}\" không?", fontSize = 13.sp, color = StuMartTextGray) },
                    confirmButton = {
                        Button(
                            onClick = {
                                showDeleteDialog = false
                                coroutineScope.launch {
                                    postToEdit.id?.let { id ->
                                        PostRepository.deletePost(id)
                                        Toast.makeText(context, "Đã xóa bài đăng thành công!", Toast.LENGTH_SHORT).show()
                                        onDismiss()
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE53935))
                        ) {
                            Text("Xóa vĩnh viễn", fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDeleteDialog = false }) { Text("Hủy", color = StuMartTextGray) }
                    },
                    containerColor = Color.White,
                    shape = RoundedCornerShape(20.dp)
                )
            }
        }
        
        Spacer(modifier = Modifier.height(32.dp))
    }
}

@Composable
fun SelectedExistingImageItem(imageUrl: String, onRemove: () -> Unit) {
    Box(
        modifier = Modifier
            .size(80.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.LightGray)
    ) {
        AsyncImage(
            model = imageUrl,
            contentDescription = "Existing Image",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .size(20.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.5f))
                .clickable { onRemove() },
            contentAlignment = Alignment.Center
        ) {
            Text("×", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun CategoryChip(icon: String, label: String, isSelected: Boolean, onClick: () -> Unit) {
    val borderColor = if (isSelected) StuMartGreen else Color(0xFFE5E7EB)
    val backgroundColor = if (isSelected) StuMartGreenContainer else Color.White
    val textColor = if (isSelected) StuMartGreen else StuMartTextDark
    val fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = backgroundColor,
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(icon, fontSize = 16.sp)
            Spacer(modifier = Modifier.width(6.dp))
            Text(label, fontSize = 13.sp, color = textColor, fontWeight = fontWeight)
        }
    }
}

@Composable
fun PostTypeChip(icon: String, label: String, isSelected: Boolean, onClick: () -> Unit = {}) {
    val borderColor = if (isSelected) StuMartGreen else Color.Transparent
    val textColor = if (isSelected) StuMartGreen else StuMartTextGray
    
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White)
            .border(2.dp, borderColor, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .clickable { onClick() }
    ) {
        Text(icon, fontSize = 20.sp)
        Spacer(modifier = Modifier.height(4.dp))
        Text(label, fontSize = 12.sp, color = textColor, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun SelectedImageItem(uri: Uri, onRemove: () -> Unit) {
    Box(
        modifier = Modifier
            .size(80.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.LightGray)
    ) {
        AsyncImage(
            model = uri,
            contentDescription = "Selected Image",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .size(20.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.5f))
                .clickable { onRemove() },
            contentAlignment = Alignment.Center
        ) {
            Text("×", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}
