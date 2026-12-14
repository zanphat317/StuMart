package com.example.stumart.data.repository

import android.util.Log
import com.example.stumart.data.supabase.Order
import com.example.stumart.data.supabase.Review
import com.example.stumart.data.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SellerRatingSummary(
    val average: Double = 0.0,
    val count: Int = 0
)

object ReviewRepository {
    private val _buyerReviews = MutableStateFlow<List<Review>>(emptyList())
    val buyerReviews: StateFlow<List<Review>> = _buyerReviews.asStateFlow()

    suspend fun fetchReviewsByBuyer(buyerId: String): List<Review> {
        return try {
            val list = SupabaseClient.client.postgrest["reviews"]
                .select { filter { eq("buyer_id", buyerId) } }
                .decodeList<Review>()
            _buyerReviews.value = list
            list
        } catch (e: Exception) {
            Log.e("REVIEW_REPO", "Lỗi tải đánh giá của người mua: ${e.message}", e)
            emptyList()
        }
    }

    suspend fun getSellerRatingSummary(sellerId: String): SellerRatingSummary {
        return try {
            val list = SupabaseClient.client.postgrest["reviews"]
                .select { filter { eq("seller_id", sellerId) } }
                .decodeList<Review>()
            if (list.isEmpty()) {
                SellerRatingSummary(average = 0.0, count = 0)
            } else {
                val avg = list.sumOf { it.rating }.toDouble() / list.size
                SellerRatingSummary(average = avg, count = list.size)
            }
        } catch (e: Exception) {
            Log.e("REVIEW_REPO", "Lỗi tải số sao trung bình người bán $sellerId: ${e.message}", e)
            SellerRatingSummary(average = 0.0, count = 0)
        }
    }

    suspend fun submitOrderReview(
        order: Order,
        buyerId: String,
        rating: Int,
        comment: String?
    ): Result<Review> {
        val orderId = order.id ?: return Result.failure(Exception("Thiếu mã đơn hàng."))
        val sellerId = order.sellerId ?: return Result.failure(Exception("Không xác định được người bán."))
        val safeRating = rating.coerceIn(1, 5)
        val cleanComment = comment?.trim()?.ifBlank { null }

        return try {
            val existing = SupabaseClient.client.postgrest["reviews"]
                .select { filter { eq("order_id", orderId) } }
                .decodeSingleOrNull<Review>()

            val savedReview = if (existing != null) {
                SupabaseClient.client.postgrest["reviews"].update({
                    set("rating", safeRating)
                    set("comment", cleanComment)
                }) {
                    select()
                    filter { eq("order_id", orderId) }
                }.decodeSingle<Review>()
            } else {
                val newReview = Review(
                    orderId = orderId,
                    postId = order.postId,
                    buyerId = buyerId,
                    sellerId = sellerId,
                    rating = safeRating,
                    comment = cleanComment
                )
                SupabaseClient.client.postgrest["reviews"]
                    .insert(newReview) {
                        select()
                    }
                    .decodeSingle<Review>()
            }

            fetchReviewsByBuyer(buyerId)
            Result.success(savedReview)
        } catch (e: Exception) {
            Log.e("REVIEW_REPO", "Lỗi gửi đánh giá đơn hàng $orderId: ${e.message}", e)
            Result.failure(e)
        }
    }
}
