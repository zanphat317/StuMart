package com.example.stumart.data.repository

import com.example.stumart.data.supabase.Post
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object CartRepository {
    private val _cartItems = MutableStateFlow<List<Post>>(emptyList())
    val cartItems: StateFlow<List<Post>> = _cartItems.asStateFlow()

    fun isInCart(post: Post): Boolean {
        return _cartItems.value.any { existing -> isSamePost(existing, post) }
    }

    fun addToCart(post: Post): Boolean {
        if (isInCart(post)) return false
        _cartItems.value = listOf(post) + _cartItems.value
        return true
    }

    fun removeFromCart(post: Post) {
        _cartItems.value = _cartItems.value.filterNot { existing -> isSamePost(existing, post) }
    }

    fun clearCart() {
        _cartItems.value = emptyList()
    }

    private fun isSamePost(a: Post, b: Post): Boolean {
        return if (a.id != null && b.id != null) {
            a.id == b.id
        } else {
            a == b
        }
    }
}
