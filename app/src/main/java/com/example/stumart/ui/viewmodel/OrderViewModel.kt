package com.example.stumart.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stumart.data.repository.OrderRepository
import com.example.stumart.data.supabase.Order
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface OrderUiState {
    object Idle : OrderUiState
    object Loading : OrderUiState
    data class Success(val message: String) : OrderUiState
    data class Error(val message: String) : OrderUiState
}

class OrderViewModel : ViewModel() {
    private val _uiState = MutableStateFlow<OrderUiState>(OrderUiState.Idle)
    val uiState: StateFlow<OrderUiState> = _uiState.asStateFlow()

    val buyerOrders: StateFlow<List<Order>> = OrderRepository.buyerOrders
    val sellerOrders: StateFlow<List<Order>> = OrderRepository.sellerOrders

    fun loadBuyerOrders(buyerId: String) {
        viewModelScope.launch {
            _uiState.value = OrderUiState.Loading
            try {
                OrderRepository.fetchOrdersForBuyer(buyerId)
                _uiState.value = OrderUiState.Idle
            } catch (e: Exception) {
                _uiState.value = OrderUiState.Error(e.message ?: "Lỗi tải đơn mua")
            }
        }
    }

    fun loadSellerOrders(sellerId: String) {
        viewModelScope.launch {
            _uiState.value = OrderUiState.Loading
            try {
                OrderRepository.fetchOrdersForSeller(sellerId)
                _uiState.value = OrderUiState.Idle
            } catch (e: Exception) {
                _uiState.value = OrderUiState.Error(e.message ?: "Lỗi tải đơn bán")
            }
        }
    }

    fun createOrder(order: Order, onSuccess: (Order) -> Unit) {
        viewModelScope.launch {
            _uiState.value = OrderUiState.Loading
            val result = OrderRepository.createOrder(order)
            result.onSuccess { createdOrder ->
                _uiState.value = OrderUiState.Success("Tạo đơn hàng thành công!")
                onSuccess(createdOrder)
            }.onFailure { exception ->
                _uiState.value = OrderUiState.Error("Không thể tạo đơn hàng: ${exception.message}")
            }
        }
    }

    fun confirmPaymentTransferred(orderId: String, buyerId: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _uiState.value = OrderUiState.Loading
            val result = OrderRepository.updateOrderStatus(orderId, "PAID_WAITING_CONFIRM")
            result.onSuccess {
                OrderRepository.fetchOrdersForBuyer(buyerId)
                _uiState.value = OrderUiState.Success("Đã xác nhận chuyển khoản! Đang chờ người bán xác nhận.")
                onSuccess()
            }.onFailure { exception ->
                _uiState.value = OrderUiState.Error("Lỗi xác nhận chuyển khoản: ${exception.message}")
            }
        }
    }

    fun confirmReceivedMoney(orderId: String, postId: Long?, sellerId: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _uiState.value = OrderUiState.Loading
            val result = OrderRepository.updateOrderStatus(orderId, "COMPLETED", postId)
            result.onSuccess {
                OrderRepository.fetchOrdersForSeller(sellerId)
                _uiState.value = OrderUiState.Success("Đã xác nhận nhận tiền! Đơn hàng hoàn tất.")
                onSuccess()
            }.onFailure { exception ->
                _uiState.value = OrderUiState.Error("Lỗi xác nhận nhận tiền: ${exception.message}")
            }
        }
    }

    fun resetUiState() {
        _uiState.value = OrderUiState.Idle
    }
}
