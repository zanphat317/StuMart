package com.example.stumart.data.repository

import android.content.Context
import android.util.Log
import com.example.stumart.data.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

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
    private const val PREF_NAME = "stumart_reviews_cache"
    private const val KEY_LOCAL_REVIEWS = "local_reviews"

    private val json = Json { ignoreUnknownKeys = true }
    private val localReviews = mutableListOf<Review>()
    private var isCacheLoaded = false

    private val _buyerReviewsByOrder = MutableStateFlow<Map<String, Review>>(emptyMap())
    val buyerReviewsByOrder: StateFlow<Map<String, Review>> = _buyerReviewsByOrder.asStateFlow()

    private fun ensureCacheLoaded(context: Context?) {
        if (isCacheLoaded || context == null) return
        try {
            val prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            val raw = prefs.getString(KEY_LOCAL_REVIEWS, null)
            if (!raw.isNullOrBlank()) {
                val cached = json.decodeFromString<List<Review>>(raw)
                cached.forEach { review ->
                    if (localReviews.none { it.orderId == review.orderId && it.buyerId == review.buyerId }) {
                        localReviews.add(review)
                    }
                }
            }
            isCacheLoaded = true
        } catch (e: Exception) {
            Log.e("REVIEW_REPO", "Lỗi đọc cache đánh giá: ${e.message}", e)
        }
    }

    private fun persistCache(context: Context?) {
        if (context == null) return
        try {
            val prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            prefs.edit().putString(KEY_LOCAL_REVIEWS, json.encodeToString(localReviews)).apply()
        } catch (e: Exception) {
            Log.e("REVIEW_REPO", "Lỗi lưu cache đánh giá: ${e.message}", e)
        }
    }

    suspend fun fetchReviewsByBuyer(buyerId: String, context: Context? = null): Map<String, Review> {
        ensureCacheLoaded(context)
        val cachedForBuyer = localReviews.filter { it.buyerId == buyerId && !it.orderId.isNullOrBlank() }
        val map = mutableMapOf<String, Review>()
        cachedForBuyer.forEach { review ->
            review.orderId?.let { map[it] = review }
        }

        try {
            val remoteReviews = SupabaseClient.client.postgrest["reviews"]
                .select { filter { eq("buyer_id", buyerId) } }
                .decodeList<Review>()
            remoteReviews.forEach { review ->
                val ordId = review.orderId
                if (!ordId.isNullOrBlank()) {
                    map[ordId] = review
                }
            }
        } catch (e: Exception) {
            Log.e("REVIEW_REPO", "Lỗi tải danh sách đơn đã đánh giá của buyer $buyerId: ${e.message}", e)
        }

        _buyerReviewsByOrder.value = map
        return map
    }

    suspend fun submitReview(
        orderId: String,
        buyerId: String,
        sellerId: String,
        rating: Int,
        comment: String,
        context: Context? = null
    ): Result<Unit> {
        ensureCacheLoaded(context)
        val review = Review(
            id = "rev_${System.currentTimeMillis()}",
            orderId = orderId,
            buyerId = buyerId,
            sellerId = sellerId,
            rating = rating,
            comment = comment
        )
        localReviews.removeAll { it.orderId == orderId && it.buyerId == buyerId }
        localReviews.add(review)
        persistCache(context)
        _buyerReviewsByOrder.value = _buyerReviewsByOrder.value + (orderId to review)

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

            val allReviews = (remoteReviews + localReviews.filter { it.sellerId == sellerId })
                .distinctBy { if (!it.orderId.isNullOrBlank() && !it.buyerId.isNullOrBlank()) "${it.orderId}_${it.buyerId}" else it.id }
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
