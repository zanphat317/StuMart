package com.example.stumart.ui.screens.admin

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.stumart.data.repository.PostRepository
import com.example.stumart.data.repository.ProfileRepository
import com.example.stumart.data.repository.ReportRepository
import com.example.stumart.data.supabase.Post
import com.example.stumart.data.supabase.Report
import com.example.stumart.data.supabase.SupabaseClient
import com.example.stumart.data.supabase.UserProfile
import com.example.stumart.data.supabase.getEffectivePrice
import com.example.stumart.ui.components.ReportRed
import com.example.stumart.ui.components.ReportRedSoft
import com.example.stumart.ui.theme.*
import com.example.stumart.util.unaccent
import io.github.jan.supabase.gotrue.auth
import kotlinx.coroutines.launch

private enum class AdminTab {
    Users,
    Reports
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminUsersScreen(
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val currentAdminId = remember { SupabaseClient.client.auth.currentUserOrNull()?.id }

    var selectedTab by remember { mutableStateOf(AdminTab.Users) }
    var users by remember { mutableStateOf<List<UserProfile>>(emptyList()) }
    var reports by remember { mutableStateOf<List<Report>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    var searchQuery by remember { mutableStateOf("") }
    var selectedUniversity by remember { mutableStateOf("Tất cả trường") }
    var selectedStatus by remember { mutableStateOf("Tất cả") }
    var selectedReportFilter by remember { mutableStateOf("Chờ xử lý") }

    var userPendingBanToggle by remember { mutableStateOf<UserProfile?>(null) }
    var userViewingPosts by remember { mutableStateOf<UserProfile?>(null) }
    var postPendingDelete by remember { mutableStateOf<Post?>(null) }
    var previewEvidenceImageUrl by remember { mutableStateOf<String?>(null) }
    var reportPendingPostDelete by remember { mutableStateOf<Report?>(null) }
    var reportPendingBanUser by remember { mutableStateOf<Report?>(null) }
    var isProcessingAction by remember { mutableStateOf(false) }

    val allPosts by PostRepository.posts.collectAsState()

    BackHandler {
        when {
            previewEvidenceImageUrl != null -> previewEvidenceImageUrl = null
            userViewingPosts != null -> userViewingPosts = null
            else -> onBackClick()
        }
    }

    fun reloadData() {
        coroutineScope.launch {
            isLoading = true
            PostRepository.fetchPosts()
            val usersResult = ProfileRepository.getAllProfiles()
            usersResult.onSuccess { list ->
                users = list
            }.onFailure { err ->
                Toast.makeText(
                    context,
                    "Lỗi tải danh sách sinh viên: ${err.message}",
                    Toast.LENGTH_LONG
                ).show()
            }

            val reportsResult = ReportRepository.getAllReports()
            reportsResult.onSuccess { list ->
                reports = list
            }.onFailure { err ->
                Toast.makeText(
                    context,
                    "Lỗi tải danh sách báo cáo: ${err.message}",
                    Toast.LENGTH_SHORT
                ).show()
            }
            isLoading = false
        }
    }

    LaunchedEffect(Unit) {
        reloadData()
    }

    val universityOptions = remember(users) {
        val dynamicUnis = users
            .mapNotNull { it.university?.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
        listOf("Tất cả trường") + dynamicUnis
    }

    val postCountByUser = remember(allPosts) {
        allPosts.groupBy { it.userId }.mapValues { it.value.size }
    }

    val filteredUsers = remember(users, searchQuery, selectedUniversity, selectedStatus) {
        val normQuery = searchQuery.trim().unaccent()
        users.filter { user ->
            val matchesQuery = if (normQuery.isBlank()) {
                true
            } else {
                listOfNotNull(
                    user.fullName,
                    user.email,
                    user.university,
                    user.studentId,
                    user.phone
                ).any { field -> field.unaccent().contains(normQuery) }
            }

            val matchesUniversity = if (selectedUniversity == "Tất cả trường") {
                true
            } else {
                (user.university ?: "").trim().equals(selectedUniversity, ignoreCase = true)
            }

            val isBanned = user.isBanned == true
            val matchesStatus = when (selectedStatus) {
                "Hoạt động" -> !isBanned
                "Đã khóa" -> isBanned
                else -> true
            }

            matchesQuery && matchesUniversity && matchesStatus
        }
    }

    val pendingReportsCount = remember(reports) { reports.count { it.status == "PENDING" } }
    val filteredReports = remember(reports, selectedReportFilter) {
        when (selectedReportFilter) {
            "Chờ xử lý" -> reports.filter { it.status == "PENDING" }
            "Đã xử lý" -> reports.filter { it.status == "RESOLVED" }
            "Đã bỏ qua" -> reports.filter { it.status == "DISMISSED" }
            else -> reports
        }
    }

    val totalBanned = remember(users) { users.count { it.isBanned == true } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "🛡️ Trung tâm Quản trị",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = StuMartTextDark
                        )
                        Text(
                            text = "${users.size} sinh viên ($totalBanned khóa) • $pendingReportsCount báo cáo chờ",
                            fontSize = 11.sp,
                            color = StuMartTextGray
                        )
                    }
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
                    IconButton(onClick = { reloadData() }, enabled = !isLoading) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Làm mới",
                            tint = StuMartGreen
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
            TabRow(
                selectedTabIndex = selectedTab.ordinal,
                containerColor = Color.White,
                contentColor = StuMartGreen
            ) {
                Tab(
                    selected = selectedTab == AdminTab.Users,
                    onClick = { selectedTab = AdminTab.Users },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.People, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Người dùng (${users.size})", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                )
                Tab(
                    selected = selectedTab == AdminTab.Reports,
                    onClick = { selectedTab = AdminTab.Reports },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Flag,
                                contentDescription = null,
                                tint = if (pendingReportsCount > 0) ReportRed else LocalContentColor.current,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Báo cáo ($pendingReportsCount)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = if (pendingReportsCount > 0) ReportRed else Color.Unspecified
                            )
                        }
                    }
                )
            }

            if (selectedTab == AdminTab.Users) {
                // Thanh tìm kiếm & bộ lọc người dùng
                Surface(
                    color = Color.White,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = {
                                Text(
                                    "Tìm theo tên, email, MSSV, SĐT, trường...",
                                    fontSize = 13.sp,
                                    color = StuMartTextGray
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = null,
                                    tint = StuMartGreen
                                )
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Xóa từ khóa",
                                            tint = StuMartTextGray
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = StuMartGreen,
                                unfocusedBorderColor = Color(0xFFE5E7EB)
                            )
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("Tất cả", "Hoạt động", "Đã khóa").forEach { status ->
                                val selected = selectedStatus == status
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedStatus = status },
                                    label = {
                                        Text(
                                            text = status,
                                            fontSize = 12.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = StuMartGreen,
                                        selectedLabelColor = Color.White
                                    )
                                )
                            }
                        }

                        if (universityOptions.size > 1) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                universityOptions.forEach { uni ->
                                    val selected = selectedUniversity == uni
                                    Surface(
                                        onClick = { selectedUniversity = uni },
                                        shape = RoundedCornerShape(18.dp),
                                        color = if (selected) StuMartGreenContainer else StuMartLightBackground,
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) StuMartGreen else Color(0xFFE5E7EB)
                                        )
                                    ) {
                                        Text(
                                            text = uni,
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) StuMartGreen else StuMartTextDark,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (isLoading) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = StuMartGreen)
                    }
                } else if (filteredUsers.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("🔍", fontSize = 44.sp)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Không tìm thấy sinh viên phù hợp",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = StuMartTextDark
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Hãy thử thay đổi từ khóa hoặc bộ lọc trường học.",
                                fontSize = 12.sp,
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
                        items(
                            items = filteredUsers,
                            key = { it.id ?: it.email ?: it.hashCode() }
                        ) { user ->
                            val userPostsCount = if (!user.id.isNullOrBlank()) {
                                postCountByUser[user.id] ?: 0
                            } else {
                                0
                            }
                            val isSelf = !currentAdminId.isNullOrBlank() && user.id == currentAdminId

                            AdminUserCard(
                                user = user,
                                postCount = userPostsCount,
                                isSelf = isSelf,
                                onViewPostsClick = { userViewingPosts = user },
                                onToggleBanClick = { userPendingBanToggle = user }
                            )
                        }
                    }
                }
            } else {
                // TAB BÁO CÁO VI PHẠM
                Surface(
                    color = Color.White,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("Chờ xử lý", "Đã xử lý", "Đã bỏ qua", "Tất cả").forEach { filter ->
                            val selected = selectedReportFilter == filter
                            FilterChip(
                                selected = selected,
                                onClick = { selectedReportFilter = filter },
                                label = {
                                    Text(
                                        text = filter,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ReportRed,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                }

                if (isLoading) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = StuMartGreen)
                    }
                } else if (filteredReports.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("✅", fontSize = 44.sp)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Không có báo cáo nào trong mục này",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = StuMartTextDark
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Mọi báo cáo sản phẩm & đoạn chat vi phạm sẽ hiển thị tại đây.",
                                fontSize = 12.sp,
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
                        items(
                            items = filteredReports,
                            key = { it.id ?: it.hashCode() }
                        ) { report ->
                            val targetUser = users.find { it.id == report.targetUserId }
                            val isTargetAlreadyBanned = targetUser?.isBanned == true
                            val targetPostStillExists = report.targetPostId != null &&
                                allPosts.any { it.id == report.targetPostId }

                            AdminReportCard(
                                report = report,
                                isTargetAlreadyBanned = isTargetAlreadyBanned,
                                targetPostStillExists = targetPostStillExists,
                                onPreviewImageClick = { url -> previewEvidenceImageUrl = url },
                                onDeleteReportedPost = { reportPendingPostDelete = report },
                                onBanReportedUser = { reportPendingBanUser = report },
                                onMarkResolved = {
                                    val reportId = report.id ?: return@AdminReportCard
                                    coroutineScope.launch {
                                        val res = ReportRepository.updateReportStatus(reportId, "RESOLVED")
                                        res.onSuccess {
                                            reports = reports.map {
                                                if (it.id == reportId) it.copy(status = "RESOLVED") else it
                                            }
                                            Toast.makeText(context, "Đã đánh dấu đã xử lý!", Toast.LENGTH_SHORT).show()
                                        }.onFailure { err ->
                                            Toast.makeText(context, "Lỗi: ${err.message}", Toast.LENGTH_LONG).show()
                                        }
                                    }
                                },
                                onDismissReport = {
                                    val reportId = report.id ?: return@AdminReportCard
                                    coroutineScope.launch {
                                        val res = ReportRepository.updateReportStatus(reportId, "DISMISSED")
                                        res.onSuccess {
                                            reports = reports.map {
                                                if (it.id == reportId) it.copy(status = "DISMISSED") else it
                                            }
                                            Toast.makeText(context, "Đã bỏ qua báo cáo.", Toast.LENGTH_SHORT).show()
                                        }.onFailure { err ->
                                            Toast.makeText(context, "Lỗi: ${err.message}", Toast.LENGTH_LONG).show()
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

    // Hộp thoại xác nhận Khóa / Mở khóa tài khoản từ tab Người dùng
    userPendingBanToggle?.let { targetUser ->
        val currentlyBanned = targetUser.isBanned == true
        val targetName = targetUser.fullName?.ifBlank { null } ?: targetUser.email ?: "người dùng này"
        AlertDialog(
            onDismissRequest = { if (!isProcessingAction) userPendingBanToggle = null },
            title = {
                Text(
                    text = if (currentlyBanned) "Mở khóa tài khoản?" else "Khóa tài khoản?",
                    fontWeight = FontWeight.Bold,
                    color = StuMartTextDark
                )
            },
            text = {
                Text(
                    text = if (currentlyBanned) {
                        "Cho phép tài khoản \"$targetName\" (${targetUser.email ?: ""}) đăng nhập và sử dụng lại StuMart?"
                    } else {
                        "Tài khoản \"$targetName\" (${targetUser.email ?: ""}) sẽ bị chặn đăng nhập vào StuMart cho đến khi được mở khóa."
                    },
                    fontSize = 13.sp,
                    color = StuMartTextGray
                )
            },
            confirmButton = {
                Button(
                    enabled = !isProcessingAction,
                    onClick = {
                        val userId = targetUser.id
                        if (userId.isNullOrBlank()) {
                            Toast.makeText(context, "Thiếu ID người dùng", Toast.LENGTH_SHORT).show()
                            userPendingBanToggle = null
                            return@Button
                        }
                        isProcessingAction = true
                        coroutineScope.launch {
                            val newBanned = !currentlyBanned
                            val res = ProfileRepository.setUserBannedStatus(userId, newBanned)
                            res.onSuccess {
                                users = users.map {
                                    if (it.id == userId) it.copy(isBanned = newBanned) else it
                                }
                                Toast.makeText(
                                    context,
                                    if (newBanned) "Đã khóa tài khoản!" else "Đã mở khóa tài khoản!",
                                    Toast.LENGTH_SHORT
                                ).show()
                                userPendingBanToggle = null
                            }.onFailure { err ->
                                Toast.makeText(
                                    context,
                                    "Lỗi cập nhật: ${err.message}",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                            isProcessingAction = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (currentlyBanned) StuMartGreen else ReportRed
                    )
                ) {
                    Text(
                        text = if (currentlyBanned) "Mở khóa" else "Khóa ngay",
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isProcessingAction,
                    onClick = { userPendingBanToggle = null }
                ) {
                    Text("Hủy", color = StuMartTextGray)
                }
            },
            containerColor = Color.White,
            shape = RoundedCornerShape(18.dp)
        )
    }

    // BottomSheet xem các bài đăng của sinh viên & xóa bài vi phạm
    userViewingPosts?.let { selectedUser ->
        val userPosts = remember(allPosts, selectedUser.id) {
            if (!selectedUser.id.isNullOrBlank()) {
                allPosts.filter { it.userId == selectedUser.id }
            } else {
                emptyList()
            }
        }

        ModalBottomSheet(
            onDismissRequest = { userViewingPosts = null },
            containerColor = StuMartLightBackground,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    text = "📋 Bài đăng của ${selectedUser.fullName ?: selectedUser.email ?: "Sinh viên"}",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = StuMartTextDark
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${userPosts.size} bài đăng • Bấm Xóa bài nếu phát hiện vi phạm",
                    fontSize = 12.sp,
                    color = StuMartTextGray
                )
                Spacer(modifier = Modifier.height(12.dp))

                if (userPosts.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Sinh viên này chưa có bài đăng nào.",
                            fontSize = 13.sp,
                            color = StuMartTextGray
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(userPosts, key = { it.id ?: it.hashCode() }) { post ->
                            AdminUserPostRow(
                                post = post,
                                onDeleteClick = { postPendingDelete = post }
                            )
                        }
                    }
                }
            }
        }
    }

    // Hộp thoại xác nhận xóa bài vi phạm (từ tab Người dùng)
    postPendingDelete?.let { post ->
        AlertDialog(
            onDismissRequest = { if (!isProcessingAction) postPendingDelete = null },
            title = {
                Text("Xóa bài đăng vi phạm?", fontWeight = FontWeight.Bold, color = StuMartTextDark)
            },
            text = {
                Text(
                    text = "Bạn có chắc chắn muốn xóa vĩnh viễn bài \"${post.title}\" khỏi chợ StuMart?",
                    fontSize = 13.sp,
                    color = StuMartTextGray
                )
            },
            confirmButton = {
                Button(
                    enabled = !isProcessingAction,
                    onClick = {
                        val postId = post.id ?: return@Button
                        isProcessingAction = true
                        coroutineScope.launch {
                            val res = PostRepository.deletePostResult(postId)
                            res.onSuccess {
                                Toast.makeText(context, "Đã xóa bài đăng vi phạm!", Toast.LENGTH_SHORT).show()
                                postPendingDelete = null
                            }.onFailure { err ->
                                Toast.makeText(
                                    context,
                                    "Không thể xóa bài: ${err.message}",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                            isProcessingAction = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ReportRed)
                ) {
                    Text("Xóa bài", fontWeight = FontWeight.Bold, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isProcessingAction,
                    onClick = { postPendingDelete = null }
                ) {
                    Text("Hủy", color = StuMartTextGray)
                }
            },
            containerColor = Color.White,
            shape = RoundedCornerShape(18.dp)
        )
    }

    // Xác nhận xóa bài từ tab Báo cáo
    reportPendingPostDelete?.let { report ->
        AlertDialog(
            onDismissRequest = { if (!isProcessingAction) reportPendingPostDelete = null },
            title = { Text("Xóa bài bị báo cáo?", fontWeight = FontWeight.Bold, color = StuMartTextDark) },
            text = {
                Text(
                    text = "Xóa vĩnh viễn sản phẩm \"${report.targetPostTitle ?: "#${report.targetPostId}"}\" và đánh dấu báo cáo là Đã xử lý?",
                    fontSize = 13.sp,
                    color = StuMartTextGray
                )
            },
            confirmButton = {
                Button(
                    enabled = !isProcessingAction,
                    onClick = {
                        val postId = report.targetPostId
                        if (postId == null) {
                            reportPendingPostDelete = null
                            return@Button
                        }
                        isProcessingAction = true
                        coroutineScope.launch {
                            val delRes = PostRepository.deletePostResult(postId)
                            delRes.onSuccess {
                                val reportId = report.id
                                if (reportId != null) {
                                    ReportRepository.updateReportStatus(reportId, "RESOLVED", "Đã xóa bài vi phạm")
                                    reports = reports.map {
                                        if (it.id == reportId) it.copy(status = "RESOLVED") else it
                                    }
                                }
                                Toast.makeText(context, "Đã xóa bài & xử lý báo cáo!", Toast.LENGTH_SHORT).show()
                                reportPendingPostDelete = null
                            }.onFailure { err ->
                                Toast.makeText(context, "Lỗi xóa bài: ${err.message}", Toast.LENGTH_LONG).show()
                            }
                            isProcessingAction = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ReportRed)
                ) {
                    Text("Xóa & Xử lý", fontWeight = FontWeight.Bold, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isProcessingAction,
                    onClick = { reportPendingPostDelete = null }
                ) {
                    Text("Hủy", color = StuMartTextGray)
                }
            },
            containerColor = Color.White,
            shape = RoundedCornerShape(18.dp)
        )
    }

    // Xác nhận khóa tài khoản bị báo cáo từ tab Báo cáo
    reportPendingBanUser?.let { report ->
        AlertDialog(
            onDismissRequest = { if (!isProcessingAction) reportPendingBanUser = null },
            title = { Text("Khóa tài khoản bị báo cáo?", fontWeight = FontWeight.Bold, color = StuMartTextDark) },
            text = {
                Text(
                    text = "Khóa tài khoản \"${report.targetUserName ?: report.targetUserId}\" và đánh dấu báo cáo là Đã xử lý?",
                    fontSize = 13.sp,
                    color = StuMartTextGray
                )
            },
            confirmButton = {
                Button(
                    enabled = !isProcessingAction,
                    onClick = {
                        val targetUid = report.targetUserId
                        if (targetUid.isNullOrBlank()) {
                            reportPendingBanUser = null
                            return@Button
                        }
                        isProcessingAction = true
                        coroutineScope.launch {
                            val banRes = ProfileRepository.setUserBannedStatus(targetUid, true)
                            banRes.onSuccess {
                                users = users.map {
                                    if (it.id == targetUid) it.copy(isBanned = true) else it
                                }
                                val reportId = report.id
                                if (reportId != null) {
                                    ReportRepository.updateReportStatus(reportId, "RESOLVED", "Đã khóa tài khoản")
                                    reports = reports.map {
                                        if (it.id == reportId) it.copy(status = "RESOLVED") else it
                                    }
                                }
                                Toast.makeText(context, "Đã khóa tài khoản & xử lý báo cáo!", Toast.LENGTH_SHORT).show()
                                reportPendingBanUser = null
                            }.onFailure { err ->
                                Toast.makeText(context, "Lỗi khóa tài khoản: ${err.message}", Toast.LENGTH_LONG).show()
                            }
                            isProcessingAction = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ReportRed)
                ) {
                    Text("Khóa & Xử lý", fontWeight = FontWeight.Bold, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isProcessingAction,
                    onClick = { reportPendingBanUser = null }
                ) {
                    Text("Hủy", color = StuMartTextGray)
                }
            },
            containerColor = Color.White,
            shape = RoundedCornerShape(18.dp)
        )
    }

    // Xem ảnh minh chứng phóng to
    previewEvidenceImageUrl?.let { imageUrl ->
        Dialog(onDismissRequest = { previewEvidenceImageUrl = null }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.Black,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(imageUrl)
                            .crossfade(true)
                            .build(),
                        contentDescription = "Ảnh minh chứng phóng to",
                        modifier = Modifier
                            .fillMaxWidth()
                            .wrapContentHeight(),
                        contentScale = ContentScale.Fit
                    )
                    IconButton(
                        onClick = { previewEvidenceImageUrl = null },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Đóng",
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminReportCard(
    report: Report,
    isTargetAlreadyBanned: Boolean,
    targetPostStillExists: Boolean,
    onPreviewImageClick: (String) -> Unit,
    onDeleteReportedPost: () -> Unit,
    onBanReportedUser: () -> Unit,
    onMarkResolved: () -> Unit,
    onDismissReport: () -> Unit
) {
    val context = LocalContext.current
    val isPostReport = report.targetType == "POST"
    val isPending = report.status == "PENDING"

    val (statusLabel, statusBg, statusColor) = when (report.status) {
        "RESOLVED" -> Triple("Đã xử lý", Color(0xFFE8F5E9), StuMartGreen)
        "DISMISSED" -> Triple("Đã bỏ qua", Color(0xFFF3F4F6), StuMartTextGray)
        else -> Triple("Chờ xử lý", ReportRedSoft, ReportRed)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, if (isPending) Color(0xFFFFCDD2) else Color(0xFFE5E7EB)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (isPostReport) StuMartCream else Color(0xFFE3F2FD))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (isPostReport) "📦 Báo cáo sản phẩm" else "💬 Báo cáo người dùng / Chat",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isPostReport) StuMartOrange else Color(0xFF1565C0)
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(statusBg)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = statusLabel,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = statusColor
                    )
                }
            }

            Text(
                text = "🚩 Lý do: ${report.reason}",
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ReportRed
            )

            Text(
                text = "👤 Người báo cáo: ${report.reporterName ?: "Sinh viên"}",
                fontSize = 12.sp,
                color = StuMartTextDark
            )

            if (!report.targetPostTitle.isNullOrBlank()) {
                Text(
                    text = "🛍️ Sản phẩm: ${report.targetPostTitle} (#${report.targetPostId ?: "?"})",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = StuMartTextDark
                )
            }

            if (!report.targetUserName.isNullOrBlank() || !report.targetUserId.isNullOrBlank()) {
                Text(
                    text = "⚠️ Người bị báo cáo: ${report.targetUserName ?: report.targetUserId}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = StuMartTextDark
                )
            }

            if (!report.details.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ReportRedSoft.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "📝 Chi tiết: ${report.details}",
                        fontSize = 12.sp,
                        color = StuMartTextDark,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (!report.evidenceUrl.isNullOrBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "🖼️ Ảnh minh chứng (chạm để phóng to):",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = StuMartTextGray
                    )
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(report.evidenceUrl)
                            .crossfade(true)
                            .build(),
                        contentDescription = "Ảnh minh chứng",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onPreviewImageClick(report.evidenceUrl) },
                        contentScale = ContentScale.Crop
                    )
                }
            }

            if (!report.evidenceSnapshot.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFF3F4F6),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "📎 Bằng chứng đính kèm tự động:",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = StuMartTextGray
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = report.evidenceSnapshot,
                            fontSize = 11.sp,
                            color = StuMartTextDark,
                            lineHeight = 16.sp
                        )
                    }
                }
            }

            // Các nút xử lý cho Admin
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (targetPostStillExists) {
                    Button(
                        onClick = onDeleteReportedPost,
                        colors = ButtonDefaults.buttonColors(containerColor = ReportRed),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Xóa bài", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (!report.targetUserId.isNullOrBlank() && !isTargetAlreadyBanned) {
                    Button(
                        onClick = onBanReportedUser,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB71C1C)),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Khóa TK", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (isPending) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onMarkResolved,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, StuMartGreen),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = StuMartGreen),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Đã xử lý", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = onDismissReport,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color(0xFFD1D5DB)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = StuMartTextGray),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Bỏ qua", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminUserCard(
    user: UserProfile,
    postCount: Int,
    isSelf: Boolean,
    onViewPostsClick: () -> Unit,
    onToggleBanClick: () -> Unit
) {
    val isAdminRole = user.role.equals("ADMIN", ignoreCase = true)
    val isBanned = user.isBanned == true

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            1.dp,
            if (isBanned) Color(0xFFFFCDD2) else Color(0xFFE5E7EB)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = user.fullName?.ifBlank { null } ?: "Chưa cập nhật tên",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = StuMartTextDark,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isAdminRole) Color(0xFFE3F2FD) else StuMartGreenContainer)
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = if (isAdminRole) "ADMIN" else "USER",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isAdminRole) Color(0xFF1565C0) else StuMartGreen
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isBanned) ReportRedSoft else Color(0xFFE8F5E9))
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = if (isBanned) "Đã khóa" else "Hoạt động",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isBanned) Color(0xFFC62828) else StuMartGreen
                        )
                    }
                }
            }

            Text(
                text = "📧 ${user.email?.ifBlank { null } ?: "Chưa có email"}",
                fontSize = 12.sp,
                color = StuMartTextDark
            )
            Text(
                text = "🏫 ${user.university?.ifBlank { null } ?: "Chưa cập nhật trường"}",
                fontSize = 12.sp,
                color = StuMartTextGray
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "🎓 MSSV: ${user.studentId?.ifBlank { null } ?: "—"}",
                    fontSize = 12.sp,
                    color = StuMartTextGray
                )
                Text(
                    text = "📞 SĐT: ${user.phone?.ifBlank { null } ?: "—"}",
                    fontSize = 12.sp,
                    color = StuMartTextGray
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onViewPostsClick,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, StuMartGreen),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = StuMartGreen),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "📦 Bài đăng ($postCount)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (!isSelf && !isAdminRole) {
                    Button(
                        onClick = onToggleBanClick,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isBanned) StuMartGreen else ReportRed
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (isBanned) Icons.Default.LockOpen else Icons.Default.Lock,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (isBanned) "Mở khóa" else "Khóa tài khoản",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminUserPostRow(
    post: Post,
    onDeleteClick: () -> Unit
) {
    val context = LocalContext.current
    val effectivePrice = remember(post) { post.getEffectivePrice() }
    val formattedPrice = remember(effectivePrice, post.type, post.listingType) {
        when {
            post.listingType == "GIVEAWAY" || post.type == "Cho tặng" || effectivePrice <= 0 -> "Miễn phí (0đ)"
            else -> "%,d đ".format(effectivePrice).replace(',', '.')
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(0.5.dp, Color(0xFFE5E7EB))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(StuMartCream),
                contentAlignment = Alignment.Center
            ) {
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
                    Text("🦆", fontSize = 24.sp)
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = post.title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = StuMartTextDark
                )
                Text(
                    text = "${post.type} • ${post.category ?: "Khác"}",
                    fontSize = 11.sp,
                    color = StuMartTextGray
                )
                Text(
                    text = formattedPrice,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = StuMartOrange
                )
            }

            IconButton(onClick = onDeleteClick) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Xóa bài",
                    tint = ReportRed
                )
            }
        }
    }
}
