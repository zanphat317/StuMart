package com.example.stumart.ui.components

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.outlined.AddPhotoAlternate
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
import com.example.stumart.ui.theme.StuMartTextDark
import com.example.stumart.ui.theme.StuMartTextGray

val ReportRed = Color(0xFFE53935)
val ReportRedSoft = Color(0xFFFFEBEE)

@Composable
fun ReportDialog(
    targetType: String, // "POST" hoặc "USER"
    targetTitle: String,
    autoEvidenceNote: String? = null,
    isSubmitting: Boolean = false,
    onDismiss: () -> Unit,
    onSubmit: (reason: String, details: String, evidenceImageUri: Uri?) -> Unit
) {
    val context = LocalContext.current

    val reasons = remember(targetType) {
        if (targetType == "POST") {
            listOf(
                "Hàng giả / Hàng nhái / Kém chất lượng",
                "Thông tin, hình ảnh sai sự thật",
                "Hàng cấm / Vi phạm quy định trường học",
                "Giá ảo / Có dấu hiệu lừa đảo",
                "Spam / Đăng trùng lặp nhiều lần",
                "Lý do khác"
            )
        } else {
            listOf(
                "Có dấu hiệu lừa đảo / Yêu cầu chuyển khoản ngoài",
                "Ngôn từ thô tục / Quấy rối / Đe dọa",
                "Bom hàng / Không đến nhận đồ đã hẹn",
                "Spam / Gửi link độc hại",
                "Mạo danh sinh viên / Tài khoản giả mạo",
                "Lý do khác"
            )
        }
    }

    var selectedReason by remember(reasons) { mutableStateOf(reasons.first()) }
    var details by remember { mutableStateOf("") }
    var evidenceUri by remember { mutableStateOf<Uri?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
        onResult = { uri -> evidenceUri = uri }
    )

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(ReportRedSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Flag,
                        contentDescription = null,
                        tint = ReportRed,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = if (targetType == "POST") "Báo cáo sản phẩm" else "Báo cáo người dùng",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = ReportRed
                    )
                    Text(
                        text = targetTitle,
                        fontSize = 12.sp,
                        color = StuMartTextGray,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Chọn lý do báo cáo:",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = StuMartTextDark
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    reasons.forEach { reason ->
                        val selected = selectedReason == reason
                        Surface(
                            onClick = { if (!isSubmitting) selectedReason = reason },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) ReportRedSoft else Color(0xFFF9FAFB),
                            border = BorderStroke(
                                1.dp,
                                if (selected) ReportRed else Color(0xFFE5E7EB)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selected,
                                    onClick = null,
                                    colors = RadioButtonDefaults.colors(selectedColor = ReportRed)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = reason,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selected) ReportRed else StuMartTextDark
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it },
                    enabled = !isSubmitting,
                    label = { Text("Mô tả chi tiết minh chứng", fontSize = 12.sp) },
                    placeholder = {
                        Text(
                            if (targetType == "POST") {
                                "VD: Sản phẩm đăng ảnh khác thực tế, giá lừa đảo..."
                            } else {
                                "VD: Người này nhắn yêu cầu cọc trước rồi chặn..."
                            },
                            fontSize = 12.sp
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 84.dp),
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ReportRed,
                        focusedLabelColor = ReportRed
                    )
                )

                Text(
                    text = "Ảnh minh chứng (chụp màn hình / ảnh thực tế):",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = StuMartTextDark
                )

                if (evidenceUri != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFF3F4F6))
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(evidenceUri)
                                .crossfade(true)
                                .build(),
                            contentDescription = "Ảnh minh chứng",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )

                        if (!isSubmitting) {
                            Surface(
                                onClick = { evidenceUri = null },
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(26.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Xóa ảnh",
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Surface(
                        onClick = { if (!isSubmitting) photoPickerLauncher.launch("image/*") },
                        shape = RoundedCornerShape(12.dp),
                        color = ReportRedSoft.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, ReportRed.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(74.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AddPhotoAlternate,
                                contentDescription = "Đính kèm ảnh minh chứng",
                                tint = ReportRed,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Chọn ảnh minh chứng từ thư viện",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = ReportRed
                            )
                        }
                    }
                }

                if (!autoEvidenceNote.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFF3F4F6),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "📎 $autoEvidenceNote",
                            fontSize = 11.sp,
                            color = StuMartTextGray,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSubmitting,
                onClick = {
                    if (selectedReason == "Lý do khác" && details.isBlank()) {
                        Toast.makeText(
                            context,
                            "Vui lòng mô tả chi tiết lý do báo cáo",
                            Toast.LENGTH_SHORT
                        ).show()
                        return@Button
                    }
                    onSubmit(selectedReason, details.trim(), evidenceUri)
                },
                colors = ButtonDefaults.buttonColors(containerColor = ReportRed),
                shape = RoundedCornerShape(10.dp)
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Đang gửi...", fontWeight = FontWeight.Bold, color = Color.White)
                } else {
                    Text("Gửi báo cáo", fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        },
        dismissButton = {
            TextButton(enabled = !isSubmitting, onClick = onDismiss) {
                Text("Hủy", color = StuMartTextGray)
            }
        },
        containerColor = Color.White,
        shape = RoundedCornerShape(20.dp)
    )
}
