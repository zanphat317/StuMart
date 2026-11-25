package com.example.stumart.data.repository

import android.util.Log
import com.example.stumart.data.supabase.GiveawayClaim
import com.example.stumart.data.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest

object GiveawayRepository {
    suspend fun claimGiveaway(postId: Long, claimerId: String, message: String): Result<GiveawayClaim> {
        return try {
            val newClaim = GiveawayClaim(
                postId = postId,
                claimerId = claimerId,
                message = message,
                status = "PENDING"
            )
            val inserted = SupabaseClient.client.postgrest["giveaway_claims"]
                .insert(newClaim) { select() }
                .decodeSingle<GiveawayClaim>()
            Result.success(inserted)
        } catch (e: Exception) {
            Log.e("GIVEAWAY_REPO", "Lỗi đăng ký nhận đồ 0đ: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun getClaimsForPost(postId: Long): List<GiveawayClaim> {
        return try {
            SupabaseClient.client.postgrest["giveaway_claims"]
                .select { filter { eq("post_id", postId) } }
                .decodeList<GiveawayClaim>()
                .sortedByDescending { it.createdAt ?: "" }
        } catch (e: Exception) {
            Log.e("GIVEAWAY_REPO", "Lỗi lấy danh sách nhận đồ 0đ: ${e.message}", e)
            emptyList()
        }
    }

    suspend fun updateClaimStatus(claimId: String, status: String): Result<Unit> {
        return try {
            SupabaseClient.client.postgrest["giveaway_claims"].update({
                set("status", status)
            }) {
                filter { eq("id", claimId) }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("GIVEAWAY_REPO", "Lỗi cập nhật trạng thái yêu cầu 0đ: ${e.message}", e)
            Result.failure(e)
        }
    }
}
