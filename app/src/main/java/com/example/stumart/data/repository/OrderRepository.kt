package com.example.stumart.data.repository

import android.util.Log
import com.example.stumart.data.supabase.Order
import com.example.stumart.data.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object OrderRepository {
    private val _buyerOrders = MutableStateFlow<List<Order>>(emptyList())
    val buyerOrders: StateFlow<List<Order>> = _buyerOrders.asStateFlow()

    private val _sellerOrders = MutableStateFlow<List<Order>>(emptyList())
    val sellerOrders: StateFlow<List<Order>> = _sellerOrders.asStateFlow()

    suspend fun createOrder(order: Order): Result<Order> {
        return try {
            val insertedOrder = SupabaseClient.client.postgrest["orders"]
                .insert(order) {
                    select()
                }
                .decodeSingle<Order>()
            
            // Re-fetch buyer orders
            order.buyerId?.let { fetchOrdersForBuyer(it) }
            Result.success(insertedOrder)
        } catch (e: Exception) {
            Log.e("ORDER_REPO", "Lỗi tạo đơn hàng: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun updateOrderStatus(orderId: String, newStatus: String, postId: Long? = null): Result<Unit> {
        return try {
            SupabaseClient.client.postgrest["orders"].update({
                set("status", newStatus)
            }) {
                filter { eq("id", orderId) }
            }

            // Nếu người bán xác nhận nhận tiền (COMPLETED), chuyển trạng thái bài đăng sang SOLD
            if (newStatus == "COMPLETED" && postId != null) {
                try {
                    SupabaseClient.client.postgrest["posts"].update({
                        set("status", "SOLD")
                    }) {
                        filter { eq("id", postId) }
                    }
                    PostRepository.fetchPosts()
                } catch (pe: Exception) {
                    Log.e("ORDER_REPO", "Lỗi cập nhật trạng thái bài đăng SOLD: ${pe.message}", pe)
                }
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("ORDER_REPO", "Lỗi cập nhật trạng thái đơn hàng: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun openMysteryBox(orderId: String, buyerId: String): Result<String> {
        val rarities = listOf("SIÊU PHẨM 💎", "HÀNG HIẾM 🌟", "CỰC PHẨM 🔥", "ĐỒ XỊN 🎁")
        val randomRarity = rarities.random()

        return try {
            SupabaseClient.client.postgrest["orders"].update({
                set("is_mystery_opened", true)
                set("mystery_rarity_label", randomRarity)
            }) {
                filter { eq("id", orderId) }
            }
            fetchOrdersForBuyer(buyerId)
            Result.success(randomRarity)
        } catch (e: Exception) {
            Log.e("ORDER_REPO", "Lỗi mở túi mù: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun fetchOrdersForBuyer(buyerId: String): List<Order> {
        return try {
            val orders = SupabaseClient.client.postgrest["orders"]
                .select { filter { eq("buyer_id", buyerId) } }
                .decodeList<Order>()
                .sortedByDescending { it.createdAt ?: "" }
            _buyerOrders.value = orders
            orders
        } catch (e: Exception) {
            Log.e("ORDER_REPO", "Lỗi lấy danh sách đơn mua: ${e.message}", e)
            emptyList()
        }
    }

    suspend fun fetchOrdersForSeller(sellerId: String): List<Order> {
        return try {
            val orders = SupabaseClient.client.postgrest["orders"]
                .select { filter { eq("seller_id", sellerId) } }
                .decodeList<Order>()
                .sortedByDescending { it.createdAt ?: "" }
            _sellerOrders.value = orders
            orders
        } catch (e: Exception) {
            Log.e("ORDER_REPO", "Lỗi lấy danh sách đơn bán: ${e.message}", e)
            emptyList()
        }
    }
}
