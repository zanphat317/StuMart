package com.example.stumart.ui.screens.home.tabs

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.stumart.data.repository.PostRepository
import com.example.stumart.data.supabase.Post
import com.example.stumart.data.supabase.SupabaseClient
import com.example.stumart.data.supabase.getEffectivePrice
import com.example.stumart.data.supabase.isFlashSaleActive
import com.example.stumart.ui.theme.*
import io.github.jan.supabase.gotrue.auth
import java.util.Locale

@Composable
fun DiscountTab(
    onPostClick: (Post) -> Unit = {},
    onBuyClick: (Post) -> Unit = {}
) {
    val posts by PostRepository.posts.collectAsState()
    val currentUserId = remember { SupabaseClient.client.auth.currentUserOrNull()?.id }
    var selectedCategory by remember { mutableStateOf("Tất cả") }

    // Lọc bài đăng theo type == "Giá rẻ" hoặc listingType == "FLASH_SALE"
    val discountPosts = posts.filter { post ->
        val isDiscount = post.type == "Giá rẻ" || post.listingType == "FLASH_SALE"
        if (!isDiscount) return@filter false
        if (selectedCategory == "Tất cả") true
        else {
            val cat = post.category ?: "Khác"
            cat.contains(selectedCategory, ignoreCase = true) || post.title.contains(selectedCategory, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(StuMartLightBackground),
        contentPadding = PaddingValues(bottom = 32.dp)
    ) {
        // --- HEADER TỔNG (Màu Cam) ---
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = StuMartOrange,
                        shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)
                    )
                    .padding(top = 48.dp, start = 16.dp, end = 16.dp, bottom = 24.dp)
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("⚡", fontSize = 28.sp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Góc Giá Rẻ",
                            color = Color.White,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Text(
                        text = "Giảm sốc mỗi ngày – số lượng có hạn!",
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 14.sp,
                        modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
                    )

                    // Flash sale dark box with real-time countdown
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF2A1600))
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("🔥", fontSize = 24.sp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Flash Sale đang diễn ra",
                                        color = StuMartYellow,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                    Text(
                                        text = "Kết thúc sau:",
                                        color = Color.White.copy(alpha = 0.7f),
                                        fontSize = 12.sp
                                    )
                                }
                            }
                            FlashSaleHeaderTimer()
                        }
                    }
                }
            }
        }

        // --- BỘ LỌC CATEGORY (Tabs) ---
        item {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { CategoryFilterChip(text = "Tất cả", isSelected = selectedCategory == "Tất cả", onClick = { selectedCategory = "Tất cả" }) }
                item { CategoryFilterChip(text = "Sách", isSelected = selectedCategory == "Sách", onClick = { selectedCategory = "Sách" }) }
                item { CategoryFilterChip(text = "Điện tử", isSelected = selectedCategory == "Điện tử", onClick = { selectedCategory = "Điện tử" }) }
                item { CategoryFilterChip(text = "Thời trang", isSelected = selectedCategory == "Thời trang", onClick = { selectedCategory = "Thời trang" }) }
                item { CategoryFilterChip(text = "Đồ dùng", isSelected = selectedCategory == "Đồ dùng", onClick = { selectedCategory = "Đồ dùng" }) }
            }
        }

        // --- DANH SÁCH SẢN PHẨM (Items) ---
        items(discountPosts, key = { it.id ?: it.hashCode() }) { post ->
            val isOwner = !currentUserId.isNullOrBlank() && post.userId == currentUserId
            DiscountProductCard(
                post = post,
                isOwner = isOwner,
                onPostClick = { onPostClick(post) },
                onBuyClick = {
                    if (isOwner) onPostClick(post) else onBuyClick(post)
                }
            )
        }
    }
}

@Composable
fun FlashSaleHeaderTimer() {
    var timeLeftText by remember { mutableStateOf("23 : 59 : 59") }

    LaunchedEffect(Unit) {
        while (true) {
            val now = java.util.Calendar.getInstance()
            val hoursLeft = 23 - now.get(java.util.Calendar.HOUR_OF_DAY)
            val minsLeft = 59 - now.get(java.util.Calendar.MINUTE)
            val secsLeft = 59 - now.get(java.util.Calendar.SECOND)
            timeLeftText = String.format(
                Locale.getDefault(),
                "%02d : %02d : %02d",
                hoursLeft.coerceAtLeast(0),
                minsLeft.coerceAtLeast(0),
                secsLeft.coerceAtLeast(0)
            )
            kotlinx.coroutines.delay(1000)
        }
    }

    Text(
        text = timeLeftText,
        color = StuMartYellow,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp
    )
}

@Composable
fun CategoryFilterChip(text: String, isSelected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (isSelected) StuMartOrange else Color.White)
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clickable { onClick() }
    ) {
        Text(
            text = text,
            color = if (isSelected) Color.White else StuMartTextDark,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp
        )
    }
}

@Composable
fun DiscountProductCard(
    post: Post,
    isOwner: Boolean = false,
    onPostClick: () -> Unit = {},
    onBuyClick: () -> Unit = {}
) {
    val isActive = remember(post) { post.isFlashSaleActive() }
    val effectivePrice = remember(post) { post.getEffectivePrice() }
    val originalPriceVal = post.originalPrice ?: post.price.toLong()

    val formattedEffectivePrice = if (effectivePrice >= 1_000_000) "${effectivePrice / 1_000_000} triệu đ" else "%,d đ".format(effectivePrice).replace(',', '.')
    val formattedOriginalPrice = if (originalPriceVal >= 1_000_000) "${originalPriceVal / 1_000_000} triệu đ" else "%,d đ".format(originalPriceVal).replace(',', '.')

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .height(140.dp)
            .clickable { onPostClick() },
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .width(130.dp)
                    .fillMaxHeight()
                    .background(Color(0xFFFFF9E6)),
                contentAlignment = Alignment.Center
            ) {
                val isValidImage = !post.imageUrl.isNullOrBlank() && 
                    (post.imageUrl.startsWith("http://") || post.imageUrl.startsWith("https://"))

                if (isValidImage) {
                    AsyncImage(
                        model = post.imageUrl,
                        contentDescription = post.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Text("🦆", fontSize = 42.sp)
                }
                
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .clip(RoundedCornerShape(bottomEnd = 16.dp))
                        .background(if (isActive) StuMartOrange else Color.Gray)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (isActive) "🔥 SALE" else "Hết Sale",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(12.dp)
            ) {
                Text(
                    text = post.title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = StuMartTextDark,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.LightGray.copy(alpha = 0.5f))
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = post.condition,
                            fontSize = 10.sp,
                            color = StuMartTextGray,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Text(
                        text = " • ${post.location ?: "Hà Nội"}",
                        fontSize = 11.sp,
                        color = StuMartTextGray
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                
                // Giá hiển thị real-time (Sale price vs Original Price)
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = formattedEffectivePrice,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isActive) StuMartOrange else StuMartTextDark
                    )
                    if (isActive && post.salePrice != null && post.salePrice < originalPriceVal) {
                        Text(
                            text = formattedOriginalPrice,
                            fontSize = 12.sp,
                            color = Color.Gray,
                            textDecoration = TextDecoration.LineThrough
                        )
                    }
                }
                
                Spacer(modifier = Modifier.weight(1f))
                
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(Color.Gray)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = post.sellerName ?: "Sinh viên",
                            fontSize = 12.sp,
                            color = StuMartTextGray,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    
                    Button(
                        onClick = onBuyClick,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isActive || isOwner) StuMartOrange else Color.Gray
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(28.dp)
                    ) {
                        Text(
                            text = when {
                                isOwner -> "Xem bài"
                                isActive -> "Mua ngay"
                                else -> "Giá gốc"
                            },
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
