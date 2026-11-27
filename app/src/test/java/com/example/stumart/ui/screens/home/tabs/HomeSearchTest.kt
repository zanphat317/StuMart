package com.example.stumart.ui.screens.home.tabs

import com.example.stumart.data.supabase.Post
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeSearchTest {

    private fun samplePost(
        title: String = "Giáo trình Giải tích 1",
        type: String = "Bán thường",
        description: String = "Sách cũ còn mới 95%, phù hợp sinh viên năm nhất",
        category: String? = "Sách"
    ) = Post(
        id = 1L,
        title = title,
        type = type,
        price = 50000.0,
        condition = "Còn mới",
        description = description,
        category = category
    )

    @Test
    fun normalizeForSearch_handlesVietnameseDiacriticsAndCase() {
        assertEquals("dong ho dien tu", normalizeForSearch("Đồng Hồ Điện Tử"))
        assertEquals("tui mu 9k", normalizeForSearch("  TÚI   MÙ 9K  "))
        assertEquals("do cho tang 0d", normalizeForSearch("ĐỒ CHO TẶNG 0Đ"))
        assertEquals("sach giao trinh", normalizeForSearch("Sách giáo trình"))
    }

    @Test
    fun postMatchesSearch_matchesWithoutAccentsAndCaseInsensitive() {
        val post = samplePost(
            title = "Đồng hồ điện tử Casio",
            description = "Chống nước, pin bền cho sinh viên ĐH Bách Khoa",
            category = "Điện tử"
        )

        assertTrue(postMatchesSearch(post, "dong ho"))
        assertTrue(postMatchesSearch(post, "DONG HO DIEN TU"))
        assertTrue(postMatchesSearch(post, "Đồng Hồ"))
        assertTrue(postMatchesSearch(post, "đồng hồ"))
        assertTrue(postMatchesSearch(post, "dh bach khoa"))
        assertTrue(postMatchesSearch(post, "DIEN TU"))
    }

    @Test
    fun postMatchesSearch_matchesAccentedQueryAgainstUnaccentedPost() {
        val post = samplePost(
            title = "Tui mu bi an 9K",
            description = "Do dung hoc tap sieu re",
            category = "Khac"
        )

        assertTrue(postMatchesSearch(post, "Túi mù"))
        assertTrue(postMatchesSearch(post, "ĐỒ DÙNG"))
        assertTrue(postMatchesSearch(post, "siêu rẻ"))
    }

    @Test
    fun postMatchesSearch_matchesPostTypeAndHandlesNonMatching() {
        val auctionPost = samplePost(
            title = "Bàn phím cơ",
            type = "Đấu giá",
            description = "Switch mượt",
            category = "Điện tử"
        )

        assertTrue(postMatchesSearch(auctionPost, "dau gia"))
        assertTrue(postMatchesSearch(auctionPost, "ĐẤU GIÁ"))
        assertTrue(postMatchesSearch(auctionPost, "   "))
        assertFalse(postMatchesSearch(auctionPost, "máy tính bảng"))
    }
}
