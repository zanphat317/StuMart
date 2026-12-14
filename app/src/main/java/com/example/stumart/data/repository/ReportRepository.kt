package com.example.stumart.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.example.stumart.data.supabase.Report
import com.example.stumart.data.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.UUID

object ReportRepository {

    suspend fun uploadEvidenceImage(context: Context, imageUri: Uri): Result<String> {
        return withContext(Dispatchers.IO) {
            try {
                val compressedBytes = context.contentResolver.openInputStream(imageUri)?.use { stream ->
                    val bitmap = BitmapFactory.decodeStream(stream)
                    if (bitmap != null) {
                        val maxDim = 1280
                        val scale = minOf(maxDim.toFloat() / bitmap.width, maxDim.toFloat() / bitmap.height, 1f)
                        val target = if (scale < 1f) {
                            Bitmap.createScaledBitmap(
                                bitmap,
                                (bitmap.width * scale).toInt().coerceAtLeast(1),
                                (bitmap.height * scale).toInt().coerceAtLeast(1),
                                true
                            )
                        } else {
                            bitmap
                        }
                        val out = ByteArrayOutputStream()
                        target.compress(Bitmap.CompressFormat.JPEG, 82, out)
                        if (target !== bitmap) target.recycle()
                        bitmap.recycle()
                        out.toByteArray()
                    } else {
                        null
                    }
                } ?: context.contentResolver.openInputStream(imageUri)?.use { it.readBytes() }
                    ?: return@withContext Result.failure(Exception("Không thể đọc ảnh minh chứng."))

                val fileName = "reports/evidence_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.jpg"
                val bucket = SupabaseClient.client.storage.from("post-image")
                bucket.upload(path = fileName, data = compressedBytes, upsert = true)
                Result.success(bucket.publicUrl(path = fileName))
            } catch (e: Exception) {
                Log.e("REPORT_REPO", "Lỗi upload ảnh minh chứng: ${e.message}", e)
                Result.failure(e)
            }
        }
    }

    suspend fun submitReport(report: Report): Result<Unit> {
        return try {
            SupabaseClient.client.postgrest["reports"].insert(report)
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("REPORT_REPO", "Lỗi gửi báo cáo: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun getAllReports(): Result<List<Report>> {
        return try {
            val reports = SupabaseClient.client.postgrest["reports"]
                .select()
                .decodeList<Report>()
                .sortedWith(
                    compareBy<Report> {
                        when (it.status) {
                            "PENDING" -> 0
                            "RESOLVED" -> 1
                            else -> 2
                        }
                    }.thenByDescending { it.createdAt ?: "" }
                )
            Result.success(reports)
        } catch (e: Exception) {
            Log.e("REPORT_REPO", "Lỗi tải danh sách báo cáo: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun updateReportStatus(
        reportId: String,
        newStatus: String,
        adminNote: String? = null
    ): Result<Unit> {
        return try {
            val updated = SupabaseClient.client.postgrest["reports"].update({
                set("status", newStatus)
                if (adminNote != null) {
                    set("admin_note", adminNote)
                }
            }) {
                select()
                filter { eq("id", reportId) }
            }.decodeList<Report>()

            if (updated.isEmpty()) {
                return Result.failure(
                    Exception("Không thể cập nhật trạng thái báo cáo (kiểm tra quyền RLS trên Supabase).")
                )
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("REPORT_REPO", "Lỗi cập nhật báo cáo $reportId: ${e.message}", e)
            Result.failure(e)
        }
    }
}
