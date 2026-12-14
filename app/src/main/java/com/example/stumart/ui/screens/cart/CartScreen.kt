package com.example.stumart.ui.screens.cart

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ShoppingCart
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
import com.example.stumart.data.repository.CartRepository
import com.example.stumart.data.repository.PostRepository
import com.example.stumart.data.supabase.Post
import com.example.stumart.data.supabase.getEffectivePrice
import com.example.stumart.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CartScreen(
    onBackClick: () -> Unit,
    onPostClick: (Post) -> Unit,
    onBuyClick: (Post) -> Unit
) {
    val cartItems by CartRepository.cartItems.collectAsState()
    val latestPosts by PostRepository.posts.collectAsState()

    val resolvedItems = remember(cartItems, latestPosts) {
        cartItems.map { item ->
            if (item.id != null) {
                latestPosts.find { it.id == item.id } ?: item
            } else {
                item
            }
        }
    }

    val totalEstimatedPrice = remember(resolvedItems) {
        resolvedItems.sumOf { it.getEffectivePrice() }
    }

    BackHandler { onBackClick() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Giỏ hàng (${resolvedItems.size})",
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
                actions = {
                    if (resolvedItems.isNotEmpty()) {
                        TextButton(onClick = { CartRepository.clearCart() }) {
                            Text(
                                text = "Xóa tất cả",
                                color = StuMartBadgeRed,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        },
        bottomBar = {
            if (resolvedItems.isNotEmpty()) {
                Surface(
                    color = Color.White,
                    shadowElevation = 8.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Tổng tạm tính (${resolvedItems.size} sản phẩm)",
                                fontSize = 12.sp,
                                color = StuMartTextGray
                            )
                            Text(
                                text = formatCartPrice(totalEstimatedPrice),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = StuMartOrange
                            )
                        }
                    }
                }
            }
        },
        containerColor = StuMartLightBackground
    ) { paddingValues ->
        if (resolvedItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = StuMartGreenContainer,
                        modifier = Modifier.size(80.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.ShoppingCart,
                                contentDescription = null,
                                tint = StuMartGreen,
                                modifier = Modifier.size(40.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Giỏ hàng đang trống",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = StuMartTextDark
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Hãy bấm vào sản phẩm ở Trang chủ và nhấn nút thêm giỏ hàng để lưu lại nhé!",
                        fontSize = 13.sp,
                        color = StuMartTextGray,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(
                        onClick = onBackClick,
                        colors = ButtonDefaults.buttonColors(containerColor = StuMartGreen),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Khám phá sản phẩm", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(resolvedItems, key = { it.id ?: it.hashCode() }) { post ->
                    CartItemCard(
                        post = post,
                        onClick = { onPostClick(post) },
                        onBuyClick = { onBuyClick(post) },
                        onRemoveClick = { CartRepository.removeFromCart(post) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CartItemCard(
    post: Post,
    onClick: () -> Unit,
    onBuyClick: () -> Unit,
    onRemoveClick: () -> Unit
) {
    val context = LocalContext.current
    val effectivePrice = remember(post) { post.getEffectivePrice() }
    val formattedPrice = remember(effectivePrice, post.type, post.listingType) {
        when {
            post.listingType == "GIVEAWAY" || post.type == "Cho tặng" || effectivePrice <= 0 -> "Miễn phí (0đ)"
            else -> formatCartPrice(effectivePrice)
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(0.5.dp, Color(0xFFE5E7EB)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Thumbnail
            val isMysteryBox = post.listingType == "MYSTERY_BOX" || post.type == "Túi mù"
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isMysteryBox) Color(0xFF4A148C) else StuMartCream),
                contentAlignment = Alignment.Center
            ) {
                if (isMysteryBox) {
                    Text("🎁 🦆", fontSize = 26.sp)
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
                        Text("🦆", fontSize = 32.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = post.title,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = StuMartTextDark,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onRemoveClick,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Xóa khỏi giỏ hàng",
                            tint = StuMartBadgeRed,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "👤 ${post.sellerName ?: "Sinh viên"} • ${post.category ?: "Khác"}",
                    fontSize = 11.sp,
                    color = StuMartTextGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formattedPrice,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (post.listingType == "GIVEAWAY" || post.type == "Cho tặng" || effectivePrice <= 0) StuMartGreen else StuMartOrange
                    )

                    Button(
                        onClick = onBuyClick,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StuMartGreen),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text("Mua ngay", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

private fun formatCartPrice(price: Long): String {
    return if (price <= 0L) {
        "0 đ"
    } else {
        "%,d đ".format(price).replace(',', '.')
    }
}
