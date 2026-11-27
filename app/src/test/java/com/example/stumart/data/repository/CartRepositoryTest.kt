package com.example.stumart.data.repository

import com.example.stumart.data.supabase.Post
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CartRepositoryTest {

    private fun samplePost(id: Long?, title: String) = Post(
        id = id,
        title = title,
        type = "Bán thường",
        price = 50000.0,
        condition = "Mới 95%",
        description = "Mô tả"
    )

    @Before
    fun setUp() {
        CartRepository.clearCart()
    }

    @Test
    fun addToCart_preventsDuplicatesAndTracksPresence() {
        val post1 = samplePost(1L, "Sách Giải tích")
        val post2 = samplePost(2L, "Tai nghe")

        assertTrue(CartRepository.addToCart(post1))
        assertFalse(CartRepository.addToCart(post1))
        assertTrue(CartRepository.addToCart(post2))

        assertTrue(CartRepository.isInCart(post1))
        assertTrue(CartRepository.isInCart(post2))
        assertEquals(2, CartRepository.cartItems.value.size)
        assertEquals(listOf(post2, post1), CartRepository.cartItems.value)
    }

    @Test
    fun removeFromCart_andClearCart_updateState() {
        val post1 = samplePost(1L, "Sách Giải tích")
        val post2 = samplePost(2L, "Tai nghe")

        CartRepository.addToCart(post1)
        CartRepository.addToCart(post2)

        CartRepository.removeFromCart(post1)
        assertFalse(CartRepository.isInCart(post1))
        assertEquals(listOf(post2), CartRepository.cartItems.value)

        CartRepository.clearCart()
        assertTrue(CartRepository.cartItems.value.isEmpty())
    }
}
