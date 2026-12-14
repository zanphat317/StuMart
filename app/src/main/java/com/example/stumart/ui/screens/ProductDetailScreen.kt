package com.example.stumart.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.stumart.data.repository.AuctionRepository
import com.example.stumart.data.repository.CartRepository
import com.example.stumart.data.repository.GiveawayRepository
import com.example.stumart.data.repository.ProfileRepository
import com.example.stumart.data.repository.ReportRepository
import com.example.stumart.data.supabase.Post
import com.example.stumart.data.supabase.Report
import com.example.stumart.data.supabase.SupabaseClient
import com.example.stumart.data.supabase.getEffectivePrice
import com.example.stumart.data.supabase.isFlashSaleActive
import com.example.stumart.ui.components.ReportDialog
import com.example.stumart.ui.components.ReportRed
import com.example.stumart.ui.components.ReportRedSoft
import com.example.stumart.ui.theme.*
import io.github.jan.supabase.gotrue.auth
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductDetailScreen(
    post: Post,
    onBackClick: () -> Unit,
    onContactSeller: (Post) -> Unit = {},
    onBuyClick: (Post) -> Unit = {},
    onEditClick: ((Post) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    val currentUserId = remember { SupabaseClient.client.auth.currentUserOrNull()?.id }
    val isOwner = remember(post, currentUserId) {
        if (!currentUserId.isNullOrBlank()) {
            post.userId == currentUserId
        } else {
            post.userId == null
        }
    }

    var isFavorite by remember { mutableStateOf(false) }
    val cartItems by CartRepository.cartItems.collectAsState()
    val isInCart = remember(cartItems, post) {
        cartItems.any { existing ->
            if (existing.id != null && post.id != null) existing.id == post.id else existing == post
        }
    }
    var showOfferSheet by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var isSubmittingReport by remember { mutableStateOf(false) }
    var showAuctionSheet by remember { mutableStateOf(false) }
    var showGiveawayDialog by remember { mutableStateOf(false) }
    var giveawayReason by remember { mutableStateOf("") }
    var isDescriptionExpanded by remember { mutableStateOf(false) }

    BackHandler { onBackClick() }

    val listingType = remember(post) {
        when {
            !post.listingType.isNullOrBlank() && post.listingType != "NORMAL" -> post.listingType
            post.type == "Túi mù" -> "MYSTERY_BOX"
            post.type == "Đấu giá" -> "AUCTION"
            post.type == "Cho tặng" -> "GIVEAWAY"
            post.type == "Giá rẻ" -> "FLASH_SALE"
            else -> post.listingType ?: "NORMAL"
        }
    }
    val effectivePrice = remember(post) { post.getEffectivePrice() }

    val formattedPrice = remember(effectivePrice, post.type) {
        when {
            post.type == "Cho tặng" || listingType == "GIVEAWAY" || effectivePrice <= 0 -> "Miễn phí (0đ)"
            effectivePrice >= 1_000_000 -> "${(effectivePrice / 1_000_000.0).toString().removeSuffix(".0")} triệu đ"
            else -> "%,d đ".format(effectivePrice).replace(',', '.')
        }
    }

    val (badgeBgColor, badgeTextColor) = remember(listingType, post.type) {
        when {
            listingType == "FLASH_SALE" || post.type == "Giá rẻ" -> Pair(StuMartOrange, Color.White)
            listingType == "AUCTION" || post.type == "Đấu giá" -> Pair(Color(0xFFC05621), Color.White)
            listingType == "GIVEAWAY" || post.type == "Cho tặng" -> Pair(StuMartGreen, Color.White)
            listingType == "MYSTERY_BOX" || post.type == "Túi mù" -> Pair(Color(0xFF8E24AA), Color.White)
            else -> Pair(StuMartGreen, Color.White)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = StuMartLightBackground,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = post.category ?: "Chi tiết bài đăng",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = StuMartTextDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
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
                actions = {
                    IconButton(
                        onClick = {
                            isFavorite = !isFavorite
                            val msg = if (isFavorite) "Đã lưu vào danh sách yêu thích" else "Đã bỏ lưu"
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = "Favorite",
                            tint = if (isFavorite) StuMartBadgeRed else StuMartTextDark
                        )
                    }

                    IconButton(
                        onClick = {
                            val sendIntent = Intent().apply {
                                action = Intent.ACTION_SEND
                                putExtra(Intent.EXTRA_TEXT, "Xem ngay sản phẩm này trên StuMart: ${post.title} - $formattedPrice")
                                type = "text/plain"
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Chia sẻ bài đăng"))
                        }
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = "Share", tint = StuMartTextDark)
                    }

                    if (onEditClick != null && isOwner) {
                        IconButton(onClick = { onEditClick(post) }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit", tint = StuMartGreen)
                        }
                    }

                    if (!isOwner) {
                        IconButton(
                            onClick = {
                                if (currentUserId.isNullOrBlank()) {
                                    Toast.makeText(context, "Vui lòng đăng nhập để báo cáo", Toast.LENGTH_SHORT).show()
                                } else {
                                    showReportDialog = true
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Flag,
                                contentDescription = "Báo cáo sản phẩm",
                                tint = ReportRed
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        },
        bottomBar = {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = Color.White,
                shadowElevation = 8.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isOwner) {
                        val onAddToCartClick = {
                            val added = CartRepository.addToCart(post)
                            val msg = if (added) {
                                "Đã thêm vào giỏ hàng!"
                            } else {
                                "Sản phẩm đã có trong giỏ hàng!"
                            }
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }

                        when (listingType) {
                            "AUCTION" -> {
                                AddToCartIconButton(
                                    isInCart = isInCart,
                                    onClick = onAddToCartClick
                                )

                                // Đấu giá
                                OutlinedButton(
                                    onClick = { onContactSeller(post) },
                                    modifier = Modifier
                                        .weight(0.7f)
                                        .height(48.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.5.dp, StuMartGreen),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = StuMartGreen),
                                    contentPadding = PaddingValues(horizontal = 6.dp)
                                ) {
                                    Text("Chat", fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                }

                                Button(
                                    onClick = { showAuctionSheet = true },
                                    modifier = Modifier
                                        .weight(1.15f)
                                        .height(48.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC05621)),
                                    contentPadding = PaddingValues(horizontal = 6.dp)
                                ) {
                                    Text("Đặt giá ngay 🔨", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                }

                                if (post.buyNowPrice != null && post.buyNowPrice > 0) {
                                    Button(
                                        onClick = { onBuyClick(post) },
                                        modifier = Modifier
                                            .weight(0.95f)
                                            .height(48.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = StuMartGreen),
                                        contentPadding = PaddingValues(horizontal = 6.dp)
                                    ) {
                                        Text("Mua ngay", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                    }
                                }
                            }

                            "GIVEAWAY" -> {
                                AddToCartIconButton(
                                    isInCart = isInCart,
                                    onClick = onAddToCartClick
                                )

                                // Cho tặng 0đ
                                Button(
                                    onClick = { showGiveawayDialog = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = StuMartGreen)
                                ) {
                                    Text("Xin nhận đồ 0đ 🎁", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            else -> {
                                AddToCartIconButton(
                                    isInCart = isInCart,
                                    onClick = onAddToCartClick
                                )

                                // Bán thường / Flash Sale / Túi Mù
                                OutlinedButton(
                                    onClick = { showOfferSheet = true },
                                    modifier = Modifier
                                        .weight(0.85f)
                                        .height(48.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.5.dp, StuMartGreen),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = StuMartGreen),
                                    contentPadding = PaddingValues(horizontal = 6.dp)
                                ) {
                                    Text("Trả giá", fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                }

                                OutlinedButton(
                                    onClick = { onContactSeller(post) },
                                    modifier = Modifier
                                        .weight(0.95f)
                                        .height(48.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.5.dp, StuMartGreen),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = StuMartGreen),
                                    contentPadding = PaddingValues(horizontal = 6.dp)
                                ) {
                                    Text("Nhắn tin", fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                }

                                Button(
                                    onClick = { onBuyClick(post) },
                                    modifier = Modifier
                                        .weight(1.2f)
                                        .height(48.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = StuMartGreen),
                                    contentPadding = PaddingValues(horizontal = 6.dp)
                                ) {
                                    Text(
                                        text = if (listingType == "MYSTERY_BOX") "Mua Túi Mù ❓" else "Mua ngay",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    } else {
                        Button(
                            onClick = { onEditClick?.invoke(post) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = StuMartGreen)
                        ) {
                            Text("Chỉnh sửa bài đăng của bạn", fontSize = 14.sp, fontWeight = FontWeight.Bold)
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
                .verticalScroll(scrollState)
        ) {
            // 1. Ảnh Hero Gallery / Khung Túi Mù
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp)
                    .background(if (listingType == "MYSTERY_BOX") Color(0xFF4A148C) else StuMartCream),
                contentAlignment = Alignment.Center
            ) {
                if (listingType == "MYSTERY_BOX") {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("🎁❓", fontSize = 72.sp)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "TÚI MÙ BÍ ẨN (${post.mysteryTier ?: "9K"})",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            text = "Xé túi để khám phá món đồ ngẫu nhiên!",
                            color = StuMartYellow,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                } else {
                    val isValidImage = !post.imageUrl.isNullOrBlank() &&
                            (post.imageUrl.startsWith("http://") || post.imageUrl.startsWith("https://"))

                    if (isValidImage) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(post.imageUrl)
                                .crossfade(true)
                                .build(),
                            contentDescription = post.title,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(text = "🦆", fontSize = 64.sp)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Ảnh thực tế đang cập nhật", fontSize = 13.sp, color = StuMartTextGray)
                        }
                    }
                }

                // Tag Loại bài đăng
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(14.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(badgeBgColor)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = when (listingType) {
                            "FLASH_SALE" -> "⚡ FLASH SALE 24H"
                            "AUCTION" -> "🔨 ĐẤU GIÁ"
                            "GIVEAWAY" -> "🎁 CHO TẶNG 0Đ"
                            "MYSTERY_BOX" -> "❓ TÚI MÙ (${post.mysteryTier ?: "9K"})"
                            else -> post.type
                        },
                        color = badgeTextColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 2. Banner đặc biệt theo từng chế độ
            when (listingType) {
                "FLASH_SALE" -> {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        colors = CardDefaults.cardColors(containerColor = StuMartCream),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("⚡ FLASH SALE GIẢM GIÁ 24H", fontWeight = FontWeight.Black, fontSize = 14.sp, color = StuMartOrange)
                                Text("Giá ưu đãi cực sốc trong ngày!", fontSize = 11.sp, color = StuMartTextGray)
                            }
                            val orig = post.originalPrice ?: 0L
                            val sale = post.salePrice ?: effectivePrice
                            if (orig > 0 && sale < orig) {
                                val pct = ((orig - sale) * 100 / orig).toInt()
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(StuMartOrange)
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text("-$pct%", color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                "AUCTION" -> {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        colors = CardDefaults.cardColors(containerColor = StuMartGreenContainer),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("🔨", fontSize = 18.sp)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("ĐẤU GIÁ TRỰC TUYẾN", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = StuMartGreen)
                                }
                                Text("Bước giá: %,d đ".format(post.bidStep ?: 5000L), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = StuMartGreen)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Giá hiện tại: %,d đ".format(post.currentBid ?: post.startingPrice ?: effectivePrice),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Black,
                                color = StuMartGreen
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            // 3. Thông tin Giá & Tiêu đề
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(18.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            if (listingType == "FLASH_SALE" && (post.originalPrice ?: 0L) > effectivePrice) {
                                Text(
                                    text = "%,d đ".format(post.originalPrice).replace(',', '.'),
                                    fontSize = 13.sp,
                                    color = StuMartTextGray,
                                    textDecoration = TextDecoration.LineThrough
                                )
                            }
                            Text(
                                text = formattedPrice,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (post.type == "Cho tặng" || listingType == "GIVEAWAY") StuMartGreen else StuMartOrange
                            )
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(StuMartGreenContainer)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = post.category ?: "Khác",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = StuMartGreen
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = post.title,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = StuMartTextDark,
                        lineHeight = 24.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 4. Mô tả sản phẩm
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(18.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = if (listingType == "MYSTERY_BOX") "Mô tả gợi ý bí ẩn" else "Mô tả sản phẩm",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = StuMartTextDark
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    val descriptionText = post.description.ifBlank {
                        "Người bán chưa cập nhật thêm mô tả chi tiết."
                    }

                    Text(
                        text = descriptionText,
                        fontSize = 14.sp,
                        color = StuMartTextDark,
                        lineHeight = 22.sp,
                        maxLines = if (isDescriptionExpanded) Int.MAX_VALUE else 5,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (!isOwner) {
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = {
                        if (currentUserId.isNullOrBlank()) {
                            Toast.makeText(context, "Vui lòng đăng nhập để báo cáo", Toast.LENGTH_SHORT).show()
                        } else {
                            showReportDialog = true
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(46.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ReportRed,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Flag,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Báo cáo sản phẩm này",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    // Modal Đặt Giá Đấu Giá
    if (showAuctionSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAuctionSheet = false },
            containerColor = Color.White,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            val curr = post.currentBid ?: post.startingPrice ?: 0L
            val step = post.bidStep ?: 5000L
            var customBidText by remember { mutableStateOf((curr + step).toString()) }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(20.dp)
            ) {
                Text("🔨 Đặt Giá Đấu Giá", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = StuMartGreen)
                Spacer(modifier = Modifier.height(4.dp))
                Text("Giá hiện tại: %,d đ (Bước giá tối thiểu: %,d đ)".format(curr, step), fontSize = 13.sp, color = StuMartTextGray)

                Spacer(modifier = Modifier.height(16.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(step, step * 2, step * 4).forEach { addVal ->
                        SuggestionChip(
                            onClick = { customBidText = (curr + addVal).toString() },
                            label = { Text("+%,d đ".format(addVal), fontSize = 12.sp) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = customBidText,
                    onValueChange = { customBidText = it },
                    label = { Text("Số tiền bạn muốn đặt (VNĐ)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = StuMartGreen)
                )

                Spacer(modifier = Modifier.height(18.dp))

                Button(
                    onClick = {
                        val bidVal = customBidText.toLongOrNull() ?: 0L
                        if (currentUserId.isNullOrBlank() || post.id == null) {
                            Toast.makeText(context, "Vui lòng đăng nhập để đấu giá", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        coroutineScope.launch {
                            val res = AuctionRepository.placeBid(
                                postId = post.id,
                                bidderId = currentUserId,
                                bidAmount = bidVal,
                                currentBid = curr,
                                bidStep = step
                            )
                            res.onSuccess {
                                showAuctionSheet = false
                                Toast.makeText(context, "Đặt giá %,d đ thành công!".format(bidVal), Toast.LENGTH_LONG).show()
                            }.onFailure { err ->
                                Toast.makeText(context, err.message ?: "Lỗi đặt giá", Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StuMartGreen),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Xác nhận Đặt Giá", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // Dialog Xin Nhận Đồ 0đ
    if (showGiveawayDialog) {
        AlertDialog(
            onDismissRequest = { showGiveawayDialog = false },
            title = { Text("🎁 Xin nhận đồ Cho Tặng 0đ", fontWeight = FontWeight.Bold, color = StuMartGreen) },
            text = {
                Column {
                    Text("Nhập lời nhắn gửi người bán (Lý do bạn cần món đồ này):", fontSize = 13.sp, color = StuMartTextGray)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = giveawayReason,
                        onValueChange = { giveawayReason = it },
                        placeholder = { Text("VD: Mình là tân sinh viên KTX đang thiếu sách này...") },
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
                    onClick = {
                        if (giveawayReason.isBlank() || currentUserId.isNullOrBlank() || post.id == null) {
                            Toast.makeText(context, "Vui lòng nhập lý do nhận đồ", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        coroutineScope.launch {
                            val res = GiveawayRepository.claimGiveaway(post.id, currentUserId, giveawayReason.trim())
                            res.onSuccess {
                                showGiveawayDialog = false
                                Toast.makeText(context, "Đã gửi yêu cầu nhận đồ 0đ đến người bán!", Toast.LENGTH_LONG).show()
                            }.onFailure { err ->
                                Toast.makeText(context, "Lỗi: ${err.message}", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StuMartGreen)
                ) {
                    Text("Gửi yêu cầu", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showGiveawayDialog = false }) { Text("Hủy", color = Color.Gray) }
            },
            containerColor = Color.White,
            shape = RoundedCornerShape(20.dp)
        )
    }

    // Modal Trả giá
    if (showOfferSheet) {
        ModalBottomSheet(
            onDismissRequest = { showOfferSheet = false },
            containerColor = Color.White,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            OfferBottomSheetContent(
                originalPrice = effectivePrice.toDouble(),
                onDismiss = { showOfferSheet = false },
                onSendOffer = { offerPrice, note ->
                    showOfferSheet = false
                    Toast.makeText(context, "Đã gửi đề nghị giá %,d đ đến người bán!".format(offerPrice.toInt()), Toast.LENGTH_LONG).show()
                }
            )
        }
    }

    if (showReportDialog) {
        val autoPostSnapshot = remember(post, formattedPrice, listingType) {
            buildString {
                append("Sản phẩm #${post.id ?: "?"}: ${post.title}")
                append("\nGiá: $formattedPrice • Loại: ${post.type}")
                append("\nNgười bán: ${post.sellerName ?: "Sinh viên"}")
                if (listingType != "MYSTERY_BOX" && !post.imageUrl.isNullOrBlank()) {
                    append("\nẢnh SP: ${post.imageUrl}")
                }
            }
        }

        ReportDialog(
            targetType = "POST",
            targetTitle = post.title,
            autoEvidenceNote = "Hệ thống tự động đính kèm thông tin bài đăng & người bán gửi Admin.",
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
                        targetType = "POST",
                        targetPostId = post.id,
                        targetPostTitle = post.title,
                        targetUserId = post.userId,
                        targetUserName = post.sellerName,
                        reason = reason,
                        details = details.ifBlank { null },
                        evidenceUrl = uploadedEvidenceUrl,
                        evidenceSnapshot = autoPostSnapshot
                    )

                    val submitRes = ReportRepository.submitReport(report)
                    isSubmittingReport = false
                    submitRes.onSuccess {
                        showReportDialog = false
                        Toast.makeText(
                            context,
                            "Đã gửi báo cáo kèm minh chứng đến Admin!",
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
private fun AttributePill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(StuMartLightBackground)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Column {
            Text(label, fontSize = 11.sp, color = StuMartTextGray)
            Spacer(modifier = Modifier.height(2.dp))
            Text(value, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = StuMartTextDark, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun OfferBottomSheetContent(
    originalPrice: Double,
    onDismiss: () -> Unit,
    onSendOffer: (Double, String) -> Unit
) {
    var offerPriceText by remember { mutableStateOf("") }
    var offerNote by remember { mutableStateOf("") }

    val discount5 = remember(originalPrice) { (originalPrice * 0.95).toInt() }
    val discount10 = remember(originalPrice) { (originalPrice * 0.90).toInt() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Đề xuất mức giá bạn muốn mua", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = StuMartTextDark)
            IconButton(onClick = onDismiss) {
                Icon(Icons.Filled.Close, contentDescription = "Đóng", tint = StuMartTextGray)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(Pair("-5%", discount5), Pair("-10%", discount10)).forEach { (label, value) ->
                SuggestionChip(
                    onClick = { offerPriceText = value.toString() },
                    label = { Text("$label (%,dđ)".format(value), fontSize = 12.sp) }
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = offerPriceText,
            onValueChange = { offerPriceText = it },
            label = { Text("Số tiền bạn muốn trả (VNĐ)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = StuMartGreen)
        )

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = {
                val price = offerPriceText.toDoubleOrNull() ?: originalPrice
                onSendOffer(price, offerNote)
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = StuMartGreen)
        ) {
            Text("Gửi đề nghị giá", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun AddToCartIconButton(
    isInCart: Boolean,
    onClick: () -> Unit
) {
    OutlinedIconButton(
        onClick = onClick,
        modifier = Modifier.size(48.dp),
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.5.dp, StuMartGreen),
        colors = IconButtonDefaults.outlinedIconButtonColors(
            containerColor = if (isInCart) StuMartGreenContainer else Color.White,
            contentColor = StuMartGreen
        )
    ) {
        Icon(
            imageVector = Icons.Outlined.AddShoppingCart,
            contentDescription = "Thêm vào giỏ hàng",
            modifier = Modifier.size(22.dp)
        )
    }
}
