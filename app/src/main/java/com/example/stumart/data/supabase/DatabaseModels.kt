package com.example.stumart.data.supabase

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.Instant

@Serializable
data class UserProfile(
    val id: String? = null,
    val email: String? = null,
    @SerialName("full_name") val fullName: String? = null,
    @SerialName("student_id") val studentId: String? = null,
    val university: String? = null,
    val phone: String? = null,
    @SerialName("bank_id") val bankId: String? = null,
    @SerialName("account_no") val accountNo: String? = null,
    @SerialName("account_name") val accountName: String? = null,
    val role: String? = "USER",
    @SerialName("is_banned") val isBanned: Boolean? = false,
    @SerialName("avatar_url") val avatarUrl: String? = null
)

@Serializable
data class Post(
    val id: Long? = null, // ID kiểu int8 (bigint) do Supabase tự sinh
    val title: String,
    val type: String, // VD: "Bán thường", "Giá rẻ", "Cho tặng", "Đấu giá", "Túi mù"
    val price: Double,
    val condition: String,
    val description: String,
    val category: String? = "Khác",
    @SerialName("seller_name") val sellerName: String? = null,
    val location: String? = null,
    @SerialName("image_url") val imageUrl: String? = null,
    @SerialName("user_id") val userId: String? = null, // Liên kết đến người đăng
    val status: String? = null, // VD: "AVAILABLE", "SOLD"

    // 4 Chế độ đăng bán đặc biệt
    @SerialName("listing_type") val listingType: String? = "NORMAL", // 'NORMAL', 'FLASH_SALE', 'AUCTION', 'GIVEAWAY', 'MYSTERY_BOX'
    
    // 1. Flash Sale 24h
    @SerialName("original_price") val originalPrice: Long? = null,
    @SerialName("sale_price") val salePrice: Long? = null,
    @SerialName("sale_end_time") val saleEndTime: String? = null,

    // 2. Đấu giá trực tuyến
    @SerialName("starting_price") val startingPrice: Long? = null,
    @SerialName("current_bid") val currentBid: Long? = null,
    @SerialName("bid_step") val bidStep: Long? = 5000L,
    @SerialName("buy_now_price") val buyNowPrice: Long? = null,
    @SerialName("auction_start_time") val auctionStartTime: String? = null,
    @SerialName("auction_end_time") val auctionEndTime: String? = null,
    @SerialName("highest_bidder_id") val highestBidderId: String? = null,

    // 4. Túi mù (Mystery Box)
    @SerialName("secret_title") val secretTitle: String? = null,
    @SerialName("secret_images") val secretImages: List<String>? = null,
    @SerialName("mystery_tier") val mysteryTier: String? = null, // '9K' hoặc '99K'

    // Vector HSV 128 chiều cho tìm kiếm bằng hình ảnh (pgvector)
    val embedding: String? = null
)

@Serializable
data class MatchedPost(
    val id: Long,
    val similarity: Double
)

// Extension functions cho Post
fun Post.isFlashSaleActive(): Boolean {
    if (listingType != "FLASH_SALE" && type != "Giá rẻ") return false
    val endTime = saleEndTime ?: return false
    return try {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            val endInstant = Instant.parse(endTime)
            Instant.now().isBefore(endInstant)
        } else {
            true
        }
    } catch (e: Exception) {
        true
    }
}

fun Post.getEffectivePrice(): Long {
    return when {
        isFlashSaleActive() -> salePrice ?: originalPrice ?: price.toLong()
        listingType == "FLASH_SALE" || type == "Giá rẻ" -> originalPrice ?: price.toLong()
        listingType == "GIVEAWAY" || type == "Cho tặng" -> 0L
        listingType == "AUCTION" || type == "Đấu giá" -> currentBid ?: startingPrice ?: price.toLong()
        listingType == "MYSTERY_BOX" || type == "Túi mù" -> if (mysteryTier == "99K") 99000L else 9000L
        else -> price.toLong()
    }
}

fun Post.isAuctionActive(): Boolean {
    if (listingType != "AUCTION" && type != "Đấu giá") return true
    val endTimeStr = auctionEndTime ?: return true
    return try {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            val endInstant = Instant.parse(endTimeStr)
            Instant.now().isBefore(endInstant)
        } else {
            true
        }
    } catch (e: Exception) {
        true
    }
}

@Serializable
data class Order(
    val id: String? = null,
    @SerialName("post_id") val postId: Long? = null,
    @SerialName("buyer_id") val buyerId: String? = null,
    @SerialName("seller_id") val sellerId: String? = null,
    val amount: Long? = null,
    @SerialName("payment_method") val paymentMethod: String? = null, // 'VIETQR' hoặc 'COD'
    val status: String? = null, // 'PENDING', 'PAID_WAITING_CONFIRM', 'COMPLETED'
    @SerialName("created_at") val createdAt: String? = null,

    // Mở Túi mù
    @SerialName("is_mystery_opened") val isMysteryOpened: Boolean? = false,
    @SerialName("mystery_rarity_label") val mysteryRarityLabel: String? = null
)

@Serializable
data class Conversation(
    val id: String? = null,
    @SerialName("post_id") val postId: Long? = null,
    @SerialName("buyer_id") val buyerId: String? = null,
    @SerialName("seller_id") val sellerId: String? = null,
    @SerialName("last_message") val lastMessage: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null
)

@Serializable
data class Message(
    val id: String? = null,
    @SerialName("conversation_id") val conversationId: String? = null,
    @SerialName("sender_id") val senderId: String? = null,
    val content: String? = null,
    @SerialName("message_type") val messageType: String? = "TEXT", // 'TEXT', 'OFFER', 'SYSTEM'
    @SerialName("created_at") val createdAt: String? = null
)

@Serializable
data class AuctionBid(
    val id: String? = null,
    @SerialName("post_id") val postId: Long? = null,
    @SerialName("bidder_id") val bidderId: String? = null,
    @SerialName("bid_amount") val bidAmount: Long? = null,
    @SerialName("created_at") val createdAt: String? = null
)

@Serializable
data class GiveawayClaim(
    val id: String? = null,
    @SerialName("post_id") val postId: Long? = null,
    @SerialName("claimer_id") val claimerId: String? = null,
    val message: String? = null,
    val status: String? = "PENDING", // 'PENDING', 'ACCEPTED', 'REJECTED'
    @SerialName("created_at") val createdAt: String? = null
)

@Serializable
data class Report(
    val id: String? = null,
    @SerialName("reporter_id") val reporterId: String? = null,
    @SerialName("reporter_name") val reporterName: String? = null,
    @SerialName("target_user_id") val targetUserId: String? = null,
    @SerialName("target_user_name") val targetUserName: String? = null,
    @SerialName("target_post_id") val targetPostId: Long? = null,
    @SerialName("target_post_title") val targetPostTitle: String? = null,
    @SerialName("target_type") val targetType: String? = null, // 'USER' hoặc 'POST'
    @SerialName("conversation_id") val conversationId: String? = null,
    val reason: String? = null,
    val details: String? = null,
    @SerialName("evidence_url") val evidenceUrl: String? = null,
    @SerialName("evidence_snapshot") val evidenceSnapshot: String? = null,
    val status: String? = "PENDING", // 'PENDING', 'RESOLVED', 'REJECTED'
    @SerialName("created_at") val createdAt: String? = null
)
