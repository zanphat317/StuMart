package com.example.stumart.data.repository

import android.util.Log
import com.example.stumart.data.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Review(
    val id: String? = null,
    @SerialName("order_id") val orderId: String? = null,
    @SerialName("buyer_id") val buyerId: String? = null,
    @SerialName("seller_id") val sellerId: String? = null,
    val rating: Int = 5,
    val comment: String? = null,
    @SerialName("created_at") val createdAt: String? = null
)

object ReviewRepository {
    private val localReviews = mutableListOf<Review>()

    suspend fun submitReview(orderId: String, buyerId: String, sellerId: String, rating: Int, comment: String): Result<Unit> {
        val review = Review(
            id = "rev_${System.currentTimeMillis()}",
            orderId = orderId,
            buyerId = buyerId,
            sellerId = sellerId,
            rating = rating,
            comment = comment
        )
        localReviews.add(review)
        try {
            SupabaseClient.client.postgrest["reviews"].insert(review)
            return Result.success(Unit)
        } catch (e: Exception) {
            Log.e("REVIEW_REPO", "Lỗi lưu đánh giá lên Supabase: ${e.message}", e)
            return Result.success(Unit)
        }
    }

    suspend fun getSellerAverageRating(sellerId: String): Pair<Double, Int> {
        return try {
            val remoteReviews = SupabaseClient.client.postgrest["reviews"]
                .select { filter { eq("seller_id", sellerId) } }
                .decodeList<Review>()
            
            val allReviews = (remoteReviews + localReviews.filter { it.sellerId == sellerId }).distinctBy { it.id }
            if (allReviews.isEmpty()) {
                return Pair(5.0, 0)
            }
            val avg = allReviews.map { it.rating }.average()
            Pair(avg, allReviews.size)
        } catch (e: Exception) {
            Log.e("REVIEW_REPO", "Lỗi lấy đánh giá seller $sellerId: ${e.message}", e)
            val filtered = localReviews.filter { it.sellerId == sellerId }
            if (filtered.isEmpty()) Pair(5.0, 0) else Pair(filtered.map { it.rating }.average(), filtered.size)
        }
    }
}
