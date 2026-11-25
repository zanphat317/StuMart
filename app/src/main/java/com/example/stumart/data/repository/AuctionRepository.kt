package com.example.stumart.data.repository

import android.util.Log
import com.example.stumart.data.supabase.AuctionBid
import com.example.stumart.data.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest

object AuctionRepository {
    suspend fun placeBid(
        postId: Long,
        bidderId: String,
        bidAmount: Long,
        currentBid: Long,
        bidStep: Long
    ): Result<Unit> {
        val minRequired = currentBid + bidStep
        if (bidAmount < minRequired) {
            return Result.failure(Exception("Giá đặt phải lớn hơn hoặc bằng %,d đ".format(minRequired)))
        }

        return try {
            val newBid = AuctionBid(
                postId = postId,
                bidderId = bidderId,
                bidAmount = bidAmount
            )
            SupabaseClient.client.postgrest["auction_bids"].insert(newBid)

            // Cập nhật giá cao nhất và ID người đặt cao nhất ở bảng posts
            SupabaseClient.client.postgrest["posts"].update({
                set("current_bid", bidAmount)
                set("highest_bidder_id", bidderId)
            }) {
                filter { eq("id", postId) }
            }

            PostRepository.fetchPosts()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("AUCTION_REPO", "Lỗi đặt giá đấu giá: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun getBidsForPost(postId: Long): List<AuctionBid> {
        return try {
            SupabaseClient.client.postgrest["auction_bids"]
                .select { filter { eq("post_id", postId) } }
                .decodeList<AuctionBid>()
                .sortedByDescending { it.bidAmount ?: 0L }
        } catch (e: Exception) {
            Log.e("AUCTION_REPO", "Lỗi lấy danh sách lượt đấu giá: ${e.message}", e)
            emptyList()
        }
    }
}
