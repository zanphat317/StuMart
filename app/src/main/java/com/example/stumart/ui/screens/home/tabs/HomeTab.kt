package com.example.stumart.ui.screens.home.tabs

import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.outlined.*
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.stumart.data.repository.PostRepository
import com.example.stumart.data.repository.UserPreferenceRepository
import com.example.stumart.data.repository.VisualSearchRepository
import com.example.stumart.data.supabase.MatchedPost
import com.example.stumart.data.supabase.Post
import com.example.stumart.data.supabase.getEffectivePrice
import com.example.stumart.ui.theme.*
import com.example.stumart.util.ImageEmbeddingUtils
import com.example.stumart.util.unaccent
import kotlinx.coroutines.launch
import java.text.Normalizer
import java.util.Locale

@Composable
fun HomeTab(
    userName: String = "Khoa Mai Dang",
    userUniversity: String = "ĐH Bách Khoa Hà Nội",
    unreadCount: Int = 0,
    cartCount: Int = 0,
    onSearchClick: () -> Unit = {},
    onCategoryClick: (String) -> Unit = {},
    onPostClick: (Post) -> Unit = {},
    onCartClick: () -> Unit = {},
    onChatClick: () -> Unit = {},
    onNotificationClick: () -> Unit = {},
    onBannerClick: () -> Unit = {}
) {
    val posts by PostRepository.posts.collectAsState()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var selectedCategory by remember { mutableStateOf("Tất cả") }
    var searchQuery by remember { mutableStateOf("") }
    var showAISearchDialog by remember { mutableStateOf(false) }
    var matchedPostsOrder by remember { mutableStateOf<List<Long>?>(null) }
    var matchedSimilarities by remember { mutableStateOf<Map<Long, Double>>(emptyMap()) }
    var searchedImageUri by remember { mutableStateOf<Uri?>(null) }
    var aiDetectedName by remember { mutableStateOf<String?>(null) }

    val viewedKeywordsMap by UserPreferenceRepository.viewedKeywords.collectAsState()
    var dismissIntentBanner by remember { mutableStateOf(false) }

    val topKeyword = remember(posts, viewedKeywordsMap) {
        val keywords = viewedKeywordsMap.entries.sortedByDescending { it.value }.map { it.key }
        keywords.firstOrNull { kw -> posts.any { it.title.unaccent().contains(kw) || (it.category ?: "").unaccent().contains(kw) } }
    }

    val matchedNewPost = remember(posts, topKeyword) {
        if (topKeyword != null) {
            posts.firstOrNull { post ->
                post.title.unaccent().contains(topKeyword) || (post.category ?: "").unaccent().contains(topKeyword)
            }
        } else null
    }

    LaunchedEffect(Unit) {
        PostRepository.fetchPosts()
        PostRepository.backfillMissingEmbeddings()
    }

    LaunchedEffect(searchQuery) {
        if (searchQuery.isNotBlank() && searchQuery.length >= 2) {
            UserPreferenceRepository.recordSearch(searchQuery)
        }
    }

    // Lọc bài đăng theo danh mục, từ khóa và kết quả tìm kiếm bằng hình ảnh
    val filteredPosts = remember(posts, selectedCategory, searchQuery, matchedPostsOrder) {
        val baseFiltered = posts.filter { post ->
            val matchesCategory = when (selectedCategory) {
                "Tất cả" -> true
                "🎁 Đồ 0đ" -> post.listingType == "GIVEAWAY" || post.type == "Cho tặng" || post.price <= 0
                "⚡ Deal rẻ" -> post.listingType == "FLASH_SALE" || post.type == "Giá rẻ"
                "🔨 Đấu giá" -> post.listingType == "AUCTION" || post.type == "Đấu giá"
                "❓ Túi mù" -> post.listingType == "MYSTERY_BOX" || post.type == "Túi mù"
                else -> {
                    val cat = post.category ?: "Khác"
                    cat.contains(selectedCategory.replace(Regex("^[\\p{So}\\p{Cn}]\\s*"), ""), ignoreCase = true) ||
                            post.title.contains(selectedCategory.replace(Regex("^[\\p{So}\\p{Cn}]\\s*"), ""), ignoreCase = true)
                }
            }

            val matchesSearch = postMatchesSearch(post, searchQuery)
            val matchesImage = if (matchedPostsOrder != null) {
                post.id != null && matchedPostsOrder!!.contains(post.id)
            } else {
                true
            }

            matchesCategory && matchesSearch && matchesImage
        }

        if (matchedPostsOrder != null) {
            val rankById = matchedPostsOrder!!.withIndex().associateBy({ it.value }, { it.index })
            baseFiltered.sortedBy { post -> rankById[post.id] ?: Int.MAX_VALUE }
        } else {
            // Sắp xếp cá nhân hóa thông minh: Sản phẩm người dùng quan tâm nhiều/tìm kiếm nhiều tự động nổi lên đầu
            baseFiltered.sortedByDescending { post ->
                val preferenceScore = UserPreferenceRepository.calculatePersonalizationScore(post)
                val recencyScore = (post.id ?: 0L).toDouble() / 1000000.0
                preferenceScore * 100.0 + recencyScore
            }
        }
    }

    val chunkedPosts = remember(filteredPosts) { filteredPosts.chunked(2) }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(StuMartLightBackground),
            contentPadding = PaddingValues(bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "home_greeting") {
                CampusGreetingSection(
                    userName = userName,
                    userUniversity = userUniversity,
                    unreadCount = unreadCount,
                    cartCount = cartCount,
                    onCartClick = onCartClick,
                    onChatClick = onChatClick,
                    onNotificationClick = onNotificationClick
                )
            }

            item(key = "home_bento_hub") {
                BentoQuickHub(
                    onFreeGiveawayClick = {
                        selectedCategory = "🎁 Đồ 0đ"
                        onCategoryClick("Cho tặng")
                    },
                    onDealsClick = {
                        selectedCategory = "⚡ Deal rẻ"
                        onCategoryClick("Giá rẻ")
                    }
                )
            }

            if (matchedNewPost != null && !dismissIntentBanner && selectedCategory == "Tất cả" && searchQuery.isBlank()) {
                item(key = "intent_recommendation_banner") {
                    Surface(
                        onClick = { onPostClick(matchedNewPost) },
                        shape = RoundedCornerShape(18.dp),
                        color = StuMartGreenContainer,
                        border = BorderStroke(1.5.dp, StuMartGreen),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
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
                                Text("💡", fontSize = 24.sp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Có phải bạn đang tìm \"${matchedNewPost.title}\"?",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = StuMartTextDark
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "Sản phẩm mới phù hợp với sở thích của bạn ➔",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = StuMartGreen
                                    )
                                }
                            }

                            IconButton(
                                onClick = { dismissIntentBanner = true },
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

            item(key = "home_search_filters") {
                SearchAndFilterSection(
                    searchQuery = searchQuery,
                    onSearchQueryChange = { searchQuery = it },
                    selectedCategory = selectedCategory,
                    onCategorySelect = { category ->
                        selectedCategory = category
                        onCategoryClick(category)
                    },
                    onOpenAISearch = { showAISearchDialog = true }
                )
            }

            item(key = "home_feed_header") {
                FeedHeaderSection(
                    totalItems = filteredPosts.size,
                    selectedCategory = selectedCategory,
                    searchedImageUri = searchedImageUri,
                    aiDetectedName = aiDetectedName,
                    isImageSearchActive = matchedPostsOrder != null,
                    onClearImageSearch = {
                        matchedPostsOrder = null
                        matchedSimilarities = emptyMap()
                        searchedImageUri = null
                        aiDetectedName = null
                    }
                )
            }

            if (filteredPosts.isEmpty()) {
                item(key = "home_empty_state") {
                    HomeEmptyState(
                        aiDetectedName = aiDetectedName,
                        onResetFilter = {
                            selectedCategory = "Tất cả"
                            searchQuery = ""
                            matchedPostsOrder = null
                            matchedSimilarities = emptyMap()
                            searchedImageUri = null
                            aiDetectedName = null
                        }
                    )
                }
            } else {
                items(
                    items = chunkedPosts,
                    key = { row -> row.firstOrNull()?.id ?: row.hashCode() }
                ) { rowItems ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        for (post in rowItems) {
                            Box(modifier = Modifier.weight(1f)) {
                                GridPostCard(
                                    post = post,
                                    similarity = post.id?.let { matchedSimilarities[it] },
                                    onClick = { onPostClick(post) }
                                )
                            }
                        }
                        if (rowItems.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        if (showAISearchDialog) {
            AISearchDialog(
                onDismiss = { showAISearchDialog = false },
                onTextSearchSubmit = { promptQuery ->
                    showAISearchDialog = false
                    matchedPostsOrder = null
                    matchedSimilarities = emptyMap()
                    searchedImageUri = null
                    aiDetectedName = null
                    if (promptQuery.isNotBlank()) {
                        searchQuery = promptQuery
                    }
                },
                onImageSearchResult = { imageUri, matches, promptQuery, detectedName ->
                    coroutineScope.launch {
                        val existingIds = PostRepository.posts.value.mapNotNull { it.id }.toSet()
                        if (matches.any { it.id !in existingIds }) {
                            PostRepository.fetchPosts()
                        }
                        
                        if (matches.isNotEmpty()) {
                            matchedPostsOrder = matches.map { it.id }
                            matchedSimilarities = matches.associate { it.id to it.similarity }
                        } else {
                            // Nếu không có matches, hiển thị tất cả bài đăng để người dùng không bị màn hình trắng/trống
                            matchedPostsOrder = null
                            matchedSimilarities = emptyMap()
                            Toast.makeText(
                                context,
                                "Đang hiển thị toàn bộ bài đăng trên chợ StuMart!",
                                Toast.LENGTH_SHORT
                            ).show()
                        }

                        searchedImageUri = imageUri
                        aiDetectedName = detectedName.ifBlank { null }
                        selectedCategory = "Tất cả"
                        if (promptQuery.isNotBlank() && promptQuery != detectedName) {
                            searchQuery = promptQuery.trim()
                        } else {
                            searchQuery = ""
                        }
                        showAISearchDialog = false
                    }
                }
            )
        }
    }
}

@Composable
private fun CampusGreetingSection(
    userName: String,
    userUniversity: String,
    unreadCount: Int = 0,
    cartCount: Int = 0,
    onCartClick: () -> Unit,
    onChatClick: () -> Unit,
    onNotificationClick: () -> Unit
) {
    val shortName = remember(userName) {
        userName.trim().split(' ').lastOrNull() ?: "Bạn"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = "StuMart", color = StuMartGreen, fontSize = 22.sp, fontWeight = FontWeight.Black)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "🦆", fontSize = 18.sp)
                }

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(StuMartGreenContainer)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Icon(imageVector = Icons.Filled.LocationOn, contentDescription = null, tint = StuMartGreen, modifier = Modifier.size(13.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(text = userUniversity, color = StuMartGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onCartClick, modifier = Modifier.size(44.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Surface(shape = CircleShape, color = Color.White, shadowElevation = 1.dp, modifier = Modifier.size(36.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(imageVector = Icons.Outlined.ShoppingCart, contentDescription = "Giỏ hàng", tint = StuMartTextDark, modifier = Modifier.size(19.dp))
                            }
                        }
                        if (cartCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 2.dp, y = (-2).dp)
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(StuMartBadgeRed),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (cartCount > 9) "9+" else cartCount.toString(),
                                    color = Color.White,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                IconButton(onClick = onChatClick, modifier = Modifier.size(44.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Surface(shape = CircleShape, color = Color.White, shadowElevation = 1.dp, modifier = Modifier.size(36.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(imageVector = Icons.Outlined.ChatBubbleOutline, contentDescription = "Hộp thư", tint = StuMartTextDark, modifier = Modifier.size(19.dp))
                            }
                        }
                        if (unreadCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 2.dp, y = (-2).dp)
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(StuMartBadgeRed),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (unreadCount > 9) "9+" else unreadCount.toString(),
                                    color = Color.White,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                IconButton(onClick = onNotificationClick, modifier = Modifier.size(44.dp)) {
                    Surface(shape = CircleShape, color = Color.White, shadowElevation = 1.dp, modifier = Modifier.size(36.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(imageVector = Icons.Outlined.NotificationsNone, contentDescription = "Thông báo", tint = StuMartTextDark, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(text = "Chào $shortName! Hôm nay trường mình có gì hot?", color = StuMartTextDark, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun BentoQuickHub(
    onFreeGiveawayClick: () -> Unit,
    onDealsClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            onClick = onFreeGiveawayClick,
            shape = RoundedCornerShape(18.dp),
            color = StuMartGreenContainer,
            border = BorderStroke(1.dp, StuMartGreen.copy(alpha = 0.15f)),
            modifier = Modifier
                .weight(1.15f)
                .height(115.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(StuMartGreen).padding(horizontal = 8.dp, vertical = 3.dp)) {
                        Text("🎁 GÓC 0Đ", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Text("📚", fontSize = 16.sp)
                }

                Column {
                    Text("Tủ đồ KTX Cho Tặng", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = StuMartTextDark)
                    Text("Đồ dùng sinh viên 0đ →", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = StuMartGreen)
                }
            }
        }

        Surface(
            onClick = onDealsClick,
            shape = RoundedCornerShape(18.dp),
            color = StuMartCream,
            border = BorderStroke(1.dp, StuMartOrange.copy(alpha = 0.25f)),
            modifier = Modifier
                .weight(0.95f)
                .height(115.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(StuMartOrange).padding(horizontal = 8.dp, vertical = 3.dp)) {
                        Text("⚡ FLASH SALE", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Text("🔥", fontSize = 16.sp)
                }

                Column {
                    Text("Giá Rẻ 24h -70%", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = StuMartTextDark)
                    Text("Săn deal hot trong ngày", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = StuMartOrange)
                }
            }
        }
    }
}

@Composable
private fun SearchAndFilterSection(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    selectedCategory: String,
    onCategorySelect: (String) -> Unit,
    onOpenAISearch: () -> Unit
) {
    val categories = listOf(
        "Tất cả",
        "⚡ Deal rẻ",
        "🔨 Đấu giá",
        "🎁 Đồ 0đ",
        "❓ Túi mù",
        "📚 Sách",
        "💻 Điện tử",
        "👕 Thời trang",
        "🛋️ KTX"
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color.White,
            border = BorderStroke(1.5.dp, StuMartGreen.copy(alpha = 0.6f)),
            shadowElevation = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(52.dp)
        ) {
            Row(modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(imageVector = Icons.Outlined.Search, contentDescription = null, tint = StuMartGreen, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                TextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("✨ Tìm AI / Sách, Đấu giá, Túi mù...", color = StuMartTextGray, fontSize = 13.sp) },
                    singleLine = true,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    ),
                    modifier = Modifier.weight(1f)
                )

                Surface(onClick = onOpenAISearch, shape = RoundedCornerShape(16.dp), color = StuMartGreen, modifier = Modifier.height(36.dp)) {
                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Outlined.PhotoCamera, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("AI Search", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            categories.forEach { category ->
                val isSelected = category == selectedCategory
                Surface(
                    onClick = { onCategorySelect(category) },
                    shape = RoundedCornerShape(20.dp),
                    color = if (isSelected) StuMartGreen else Color.White,
                    border = BorderStroke(1.dp, if (isSelected) StuMartGreen else Color(0xFFE5E7EB)),
                    modifier = Modifier.height(34.dp)
                ) {
                    Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp), contentAlignment = Alignment.Center) {
                        Text(category, fontSize = 12.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium, color = if (isSelected) Color.White else StuMartTextDark)
                    }
                }
            }
        }
    }
}

@Composable
fun AISearchDialog(
    onDismiss: () -> Unit,
    onTextSearchSubmit: (prompt: String) -> Unit,
    onImageSearchResult: (imageUri: Uri, matches: List<MatchedPost>, prompt: String, detectedName: String) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var promptQuery by remember { mutableStateOf("") }
    var selectedFilterCategory by remember { mutableStateOf("Tất cả") }
    var isSearching by remember { mutableStateOf(false) }

    val categories = listOf("Tất cả", "📚 Sách", "💻 Điện tử", "👕 Thời trang", "🛋️ KTX", "🎁 Đồ 0đ")

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
        onResult = { uri -> selectedImageUri = uri }
    )

    AlertDialog(
        onDismissRequest = { if (!isSearching) onDismiss() },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("🤖", fontSize = 22.sp)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    "Visual Search Gemini 2.5",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = StuMartGreen
                )
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                Text(
                    "Tải ảnh sản phẩm để AI Gemini 2.5 Flash quét và tự động tìm kiếm các bài đăng tương ứng.",
                    fontSize = 13.sp,
                    color = StuMartTextGray
                )
                Spacer(modifier = Modifier.height(12.dp))

                if (selectedImageUri != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(StuMartCream)
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(selectedImageUri)
                                .crossfade(true)
                                .build(),
                            contentDescription = "Ảnh tìm kiếm",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )

                        if (!isSearching) {
                            Surface(
                                onClick = { selectedImageUri = null },
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp)
                                    .size(28.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Xóa ảnh",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            Surface(
                                onClick = { photoPickerLauncher.launch("image/*") },
                                shape = RoundedCornerShape(10.dp),
                                color = Color.Black.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(8.dp)
                            ) {
                                Text(
                                    text = "Đổi ảnh",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                } else {
                    Surface(
                        onClick = { if (!isSearching) photoPickerLauncher.launch("image/*") },
                        shape = RoundedCornerShape(14.dp),
                        color = StuMartGreenContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, StuMartGreen.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AddPhotoAlternate,
                                contentDescription = "Chọn ảnh tìm kiếm",
                                tint = StuMartGreen,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Chọn ảnh từ thư viện",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = StuMartGreen
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text("Lọc theo nhóm hàng (tùy chọn)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = StuMartTextDark)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.forEach { cat ->
                        val isSelected = cat == selectedFilterCategory
                        Surface(
                            onClick = { selectedFilterCategory = cat },
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) StuMartGreen else StuMartLightBackground,
                            border = BorderStroke(1.dp, if (isSelected) StuMartGreen else Color(0xFFE5E7EB)),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
                                Text(cat, fontSize = 11.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium, color = if (isSelected) Color.White else StuMartTextDark)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = promptQuery,
                    onValueChange = { promptQuery = it },
                    enabled = !isSearching,
                    label = { Text("Từ khóa bổ sung (tùy chọn)", fontSize = 12.sp) },
                    placeholder = { Text("VD: Máy tính Casio 580, sách C++...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = StuMartGreen)
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !isSearching,
                onClick = {
                    val uri = selectedImageUri
                    if (uri != null) {
                        isSearching = true
                        coroutineScope.launch {
                            val allPosts = PostRepository.posts.value
                            val visualResult = VisualSearchRepository.analyzeAndSearchPosts(context, uri, allPosts)

                            visualResult.onSuccess { searchResult ->
                                isSearching = false
                                val detectedName = searchResult.analysis.detectedName ?: ""
                                val category = searchResult.analysis.category ?: ""
                                val rawMatches = searchResult.matches.filter { it.similarity >= 0.40 }

                                val matches = if (selectedFilterCategory != "Tất cả") {
                                    val catClean = selectedFilterCategory.replace(Regex("^[\\p{So}\\p{Cn}]\\s*"), "").trim()
                                    rawMatches.filter { match ->
                                        val post = allPosts.find { it.id == match.id }
                                        val postCat = post?.category ?: ""
                                        postCat.contains(catClean, ignoreCase = true)
                                    }
                                } else {
                                    rawMatches
                                }

                                if (detectedName.isNotBlank()) {
                                    Toast.makeText(
                                        context,
                                        "🤖 Gemini AI nhận diện: $detectedName",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }

                                onImageSearchResult(uri, matches, promptQuery, detectedName)
                            }.onFailure { err ->
                                Log.e("HOME_TAB", "Lỗi Gemini API: ${err.message}", err)
                                val rawOnDeviceMatches = VisualSearchRepository.searchPostsByOnDeviceVisualSimilarity(
                                    context = context,
                                    imageUri = uri,
                                    allPosts = allPosts,
                                    minSimilarityThreshold = 0.50
                                )
                                val onDeviceMatches = if (selectedFilterCategory != "Tất cả") {
                                    val catClean = selectedFilterCategory.replace(Regex("^[\\p{So}\\p{Cn}]\\s*"), "").trim()
                                    rawOnDeviceMatches.filter { match ->
                                        val post = allPosts.find { it.id == match.id }
                                        val postCat = post?.category ?: ""
                                        postCat.contains(catClean, ignoreCase = true)
                                    }
                                } else {
                                    rawOnDeviceMatches
                                }
                                isSearching = false
                                Toast.makeText(
                                    context,
                                    "Đã quét tương đồng hình ảnh trên thiết bị!",
                                    Toast.LENGTH_SHORT
                                ).show()
                                onImageSearchResult(uri, onDeviceMatches, promptQuery, "")
                            }
                        }
                    } else if (promptQuery.isNotBlank()) {
                        onTextSearchSubmit(promptQuery)
                    } else {
                        Toast.makeText(
                            context,
                            "Vui lòng chọn ảnh hoặc nhập từ khóa tìm kiếm",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = StuMartGreen)
            ) {
                if (isSearching) {
                    CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("AI Gemini đang quét...", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                } else {
                    Text("🚀 Phân tích & Tìm kiếm", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(
                enabled = !isSearching,
                onClick = onDismiss
            ) {
                Text("Hủy", color = Color.Gray)
            }
        },
        containerColor = Color.White,
        shape = RoundedCornerShape(20.dp)
    )
}

@Composable
private fun FeedHeaderSection(
    totalItems: Int,
    selectedCategory: String,
    searchedImageUri: Uri? = null,
    aiDetectedName: String? = null,
    isImageSearchActive: Boolean = false,
    onClearImageSearch: () -> Unit = {}
) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = when {
                        isImageSearchActive -> "Kết quả tìm kiếm AI bằng hình ảnh"
                        selectedCategory == "Tất cả" -> "Mới lên kệ tại trường"
                        else -> selectedCategory
                    },
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = StuMartTextDark
                )
                Text(
                    text = if (isImageSearchActive) {
                        if (!aiDetectedName.isNullOrBlank()) {
                            "🤖 Nhận diện: $aiDetectedName"
                        } else {
                            "$totalItems sản phẩm khớp nhất"
                        }
                    } else {
                        "$totalItems bài đăng quanh bạn"
                    },
                    fontSize = 12.sp,
                    color = if (isImageSearchActive && !aiDetectedName.isNullOrBlank()) StuMartGreen else StuMartTextGray,
                    fontWeight = if (isImageSearchActive && !aiDetectedName.isNullOrBlank()) FontWeight.Bold else FontWeight.Normal
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(StuMartGreenContainer)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text("🛡️ 100% Sinh viên", fontSize = 11.sp, color = StuMartGreen, fontWeight = FontWeight.Bold)
            }
        }

        if (isImageSearchActive) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = StuMartGreenContainer,
                border = BorderStroke(1.dp, StuMartGreen.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (searchedImageUri != null) {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(searchedImageUri)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = "Ảnh đang tìm",
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                        }
                        Text(
                            text = if (!aiDetectedName.isNullOrBlank()) "🤖 Gemini: $aiDetectedName" else "Đang lọc theo nhận diện AI",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = StuMartGreen,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    TextButton(
                        onClick = onClearImageSearch,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Xóa tìm ảnh",
                            tint = StuMartGreen,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Đặt lại",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = StuMartGreen
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun GridPostCard(
    post: Post,
    similarity: Double? = null,
    onClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val effectivePrice = remember(post) { post.getEffectivePrice() }

    val formattedPrice = remember(effectivePrice, post.type, post.listingType) {
        when {
            post.listingType == "GIVEAWAY" || post.type == "Cho tặng" || effectivePrice <= 0 -> "Miễn phí (0đ)"
            effectivePrice >= 1_000_000 -> "${(effectivePrice / 1_000_000.0).toString().removeSuffix(".0")} triệu đ"
            else -> "%,d đ".format(effectivePrice).replace(',', '.')
        }
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(0.5.dp, Color(0xFFE5E7EB)),
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .background(if (post.listingType == "MYSTERY_BOX") Color(0xFF4A148C) else StuMartCream),
                contentAlignment = Alignment.Center
            ) {
                if (post.listingType == "MYSTERY_BOX") {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("🎁❓", fontSize = 36.sp)
                        Text("TÚI MÙ (${post.mysteryTier ?: "9K"})", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black)
                    }
                } else {
                    val isValidImage = !post.imageUrl.isNullOrBlank() && (post.imageUrl.startsWith("http://") || post.imageUrl.startsWith("https://"))
                    if (isValidImage) {
                        AsyncImage(
                            model = ImageRequest.Builder(context).data(post.imageUrl).crossfade(true).build(),
                            contentDescription = post.title,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Text("🦆", fontSize = 44.sp)
                    }
                }

                // Tag nhãn loại bài đăng
                val (badgeBg, badgeLabel) = when (post.listingType) {
                    "FLASH_SALE" -> Pair(StuMartOrange, "⚡ Giá Rẻ 24h")
                    "AUCTION" -> Pair(Color(0xFFC05621), "🔨 Đấu giá")
                    "GIVEAWAY" -> Pair(StuMartGreen, "🎁 Cho tặng 0đ")
                    "MYSTERY_BOX" -> Pair(Color(0xFF8E24AA), "❓ Túi mù (${post.mysteryTier ?: "9K"})")
                    else -> Pair(StuMartGreen, post.type)
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .clip(RoundedCornerShape(bottomEnd = 8.dp))
                        .background(badgeBg)
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(text = badgeLabel, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
                }

                if (similarity != null) {
                    val percent = (similarity * 100).toInt().coerceIn(0, 100)
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .clip(RoundedCornerShape(bottomStart = 8.dp))
                            .background(Color.Black.copy(alpha = 0.65f))
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "$percent% khớp AI",
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                Text(
                    text = post.title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = StuMartTextDark,
                    lineHeight = 17.sp
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text(text = "👤 ${post.sellerName ?: "Sinh viên"}", fontSize = 11.sp, color = StuMartTextGray, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Box(modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(StuMartGreenContainer).padding(horizontal = 6.dp, vertical = 2.dp)) {
                        Text(text = post.category ?: "Khác", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = StuMartGreen)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = formattedPrice,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                    color = if (post.listingType == "GIVEAWAY" || post.type == "Cho tặng" || effectivePrice <= 0) StuMartGreen else StuMartOrange
                )
            }
        }
    }
}

@Composable
private fun HomeEmptyState(
    aiDetectedName: String? = null,
    onResetFilter: () -> Unit
) {
    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp, horizontal = 24.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("🦆", fontSize = 54.sp)
            Spacer(modifier = Modifier.height(10.dp))
            if (!aiDetectedName.isNullOrBlank()) {
                Text(
                    text = "Chưa có \"$aiDetectedName\" nào trên Chợ StuMart!",
                    color = StuMartTextDark,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Hãy là người đầu tiên đăng bán món đồ này nhé.",
                    color = StuMartTextGray,
                    fontSize = 13.sp
                )
            } else {
                Text("Chưa có món đồ nào trong mục này!", color = StuMartTextDark, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Spacer(modifier = Modifier.height(4.dp))
                Text("Hãy thử chọn danh mục khác hoặc là người đầu tiên đăng bán nhé.", color = StuMartTextGray, fontSize = 13.sp)
            }
            Spacer(modifier = Modifier.height(14.dp))
            OutlinedButton(onClick = onResetFilter, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, StuMartGreen), colors = ButtonDefaults.outlinedButtonColors(contentColor = StuMartGreen)) {
                Text("Xem tất cả bài đăng", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
    }
}

private val DIACRITICS_REGEX = Regex("\\p{M}+")
private val WHITESPACE_REGEX = Regex("\\s+")

internal fun normalizeForSearch(text: String): String {
    val decomposed = Normalizer.normalize(text, Normalizer.Form.NFD)
    return DIACRITICS_REGEX.replace(decomposed, "")
        .replace('đ', 'd')
        .replace('Đ', 'D')
        .lowercase(Locale.ROOT)
        .trim()
        .replace(WHITESPACE_REGEX, " ")
}

internal fun postMatchesSearch(post: Post, query: String): Boolean {
    val normalizedQuery = normalizeForSearch(query)
    if (normalizedQuery.isEmpty()) return true

    return normalizeForSearch(post.title).contains(normalizedQuery) ||
            normalizeForSearch(post.description).contains(normalizedQuery) ||
            normalizeForSearch(post.category ?: "").contains(normalizedQuery) ||
            normalizeForSearch(post.type).contains(normalizedQuery)
}
