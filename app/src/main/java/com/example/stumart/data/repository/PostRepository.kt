package com.example.stumart.data.repository

import android.net.Uri
import android.util.Log
import com.example.stumart.data.supabase.MatchedPost
import com.example.stumart.data.supabase.Post
import com.example.stumart.data.supabase.SupabaseClient
import com.example.stumart.util.ImageEmbeddingUtils
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

object PostRepository {
    private val defaultMockPosts = listOf(
        Post(
            id = 1L,
            title = "Giày thể thao sneaker trắng",
            type = "Bán thường",
            price = 70000.0,
            condition = "90%",
            description = "Giày thể thao nam nữ size 40, đi êm chân, phù hợp đi học đi chơi.",
            category = "Thời trang",
            sellerName = "crbuoi",
            location = "ĐH Bách Khoa TP.HCM",
            imageUrl = "https://images.unsplash.com/photo-1542291026-7eec264c27ff",
            listingType = "NORMAL"
        ),
        Post(
            id = 2L,
            title = "Nước giặt Omo Matic cửa trước 3kg",
            type = "Bán thường",
            price = 120000.0,
            condition = "100%",
            description = "Túi nước giặt Omo Matic chính hãng thơm lâu, sạch vết bẩn.",
            category = "Khác",
            sellerName = "phat",
            location = "ĐH Bách Khoa TP.HCM",
            imageUrl = "https://images.unsplash.com/photo-1585421514284-efb74c2b69ba",
            listingType = "NORMAL"
        ),
        Post(
            id = 3L,
            title = "Sách GTNP Tiếng Anh",
            type = "Giá rẻ",
            price = 50000.0,
            condition = "95%",
            description = "Giáo trình Ngữ pháp Tiếng Anh Đại cương đầy đủ lý thuyết và bài tập.",
            category = "Sách / Giáo trình",
            sellerName = "kvar",
            location = "ĐH Bách Khoa TP.HCM",
            imageUrl = "https://images.unsplash.com/photo-1544716278-ca5e3f4abd8c",
            listingType = "NORMAL"
        ),
        Post(
            id = 4L,
            title = "Laptop Dell Latitude Core i5",
            type = "Bán thường",
            price = 4500000.0,
            condition = "90%",
            description = "Laptop sinh viên mượt mà, dùng học lập trình, office cực tốt.",
            category = "Đồ điện tử",
            sellerName = "khoa",
            location = "ĐH Bách Khoa TP.HCM",
            imageUrl = "https://images.unsplash.com/photo-1517336714731-489689fd1ca8",
            listingType = "NORMAL"
        ),
        Post(
            id = 5L,
            title = "Áo khoác Hoodie nam nữ",
            type = "Bán thường",
            price = 150000.0,
            condition = "98%",
            description = "Áo khoác hoodie nỉ ngoại dày dặn ấm áp cho mùa đông KTX.",
            category = "Thời trang",
            sellerName = "phat",
            location = "ĐH Bách Khoa TP.HCM",
            imageUrl = "https://images.unsplash.com/photo-1556905055-8f358a7a47b2",
            listingType = "NORMAL"
        )
    )

    private val ignoredTitles = listOf("Roadmap học tập", "Poster phòng học")

    private fun isIgnored(title: String?): Boolean {
        if (title.isNullOrBlank()) return false
        val clean = title.trim()
        return ignoredTitles.any { clean.contains(it, ignoreCase = true) }
    }

    private val _posts = MutableStateFlow<List<Post>>(defaultMockPosts.filter { !isIgnored(it.title) })
    val posts: StateFlow<List<Post>> = _posts.asStateFlow()

    private val backfillMutex = Mutex()
    private var hasAttemptedBackfill = false

    init {
        _posts.value = defaultMockPosts.filter { !isIgnored(it.title) }
    }

    suspend fun purgeUnwantedPosts() {
        try {
            for (title in ignoredTitles) {
                SupabaseClient.client.postgrest["posts"].delete {
                    filter { ilike("title", "%$title%") }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    suspend fun fetchPosts() {
        try {
            // Xóa vĩnh viễn các bài không mong muốn khỏi cơ sở dữ liệu Supabase
            purgeUnwantedPosts()

            val remotePosts = SupabaseClient.client.postgrest["posts"]
                .select()
                .decodeList<Post>()
            
            val validPosts = remotePosts.filter { post -> !isIgnored(post.title) }
            if (validPosts.isNotEmpty()) {
                val sortedPosts = validPosts.sortedByDescending { it.id ?: Long.MAX_VALUE }
                _posts.value = sortedPosts
            } else if (_posts.value.isEmpty()) {
                _posts.value = defaultMockPosts.filter { !isIgnored(it.title) }
            }

            backfillMissingEmbeddings()
        } catch (e: Exception) {
            Log.e("POST_REPO", "Lỗi tải bài đăng từ Supabase, dùng dữ liệu mẫu: ${e.message}", e)
            if (_posts.value.isEmpty()) {
                _posts.value = defaultMockPosts.filter { !isIgnored(it.title) }
            }
        }
    }

    suspend fun createPost(post: Post) {
        if (isIgnored(post.title)) return
        var postToInsert = post
        if (!post.imageUrl.isNullOrBlank()) {
            try {
                val vector = if (post.imageUrl.startsWith("http://") || post.imageUrl.startsWith("https://")) {
                    ImageEmbeddingUtils.extractEmbeddingFromUrl(post.imageUrl)
                } else {
                    null
                }
                if (vector != null) {
                    postToInsert = post.copy(embedding = ImageEmbeddingUtils.formatVectorForPgVector(vector))
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        val currentList = _posts.value.filter { it.title != postToInsert.title }
        _posts.value = listOf(postToInsert) + currentList

        try {
            SupabaseClient.client.postgrest["posts"].insert(postToInsert)
            fetchPosts()
        } catch (e: Exception) {
            Log.e("POST_REPO", "Lỗi khi đăng bài lên Supabase: ${e.message}", e)
        }
    }

    suspend fun updatePost(post: Post) {
        val updatedList = _posts.value.map { existing ->
            if (existing.id != null && existing.id == post.id) post else existing
        }
        _posts.value = updatedList

        try {
            if (post.id != null) {
                SupabaseClient.client.postgrest["posts"].update(post) {
                    filter { eq("id", post.id) }
                }
            }
            fetchPosts()
        } catch (e: Exception) {
            Log.e("POST_REPO", "Lỗi khi cập nhật bài đăng trên Supabase: ${e.message}", e)
        }
    }

    suspend fun deletePost(postId: Long): Result<Unit> {
        _posts.value = _posts.value.filter { it.id != postId }
        return try {
            SupabaseClient.client.postgrest["posts"].delete {
                filter { eq("id", postId) }
            }
            fetchPosts()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("POST_REPO", "Lỗi khi xóa bài đăng trên Supabase: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun deletePostResult(postId: Long): Result<Unit> {
        return deletePost(postId)
    }

    suspend fun updateSellerInfoForUser(userId: String, newName: String, newUniversity: String) {
        val updatedList = _posts.value.map { post ->
            if (post.userId == userId) {
                post.copy(sellerName = newName, location = newUniversity)
            } else {
                post
            }
        }
        _posts.value = updatedList

        try {
            SupabaseClient.client.postgrest["posts"].update({
                set("seller_name", newName)
                set("location", newUniversity)
            }) {
                filter { eq("user_id", userId) }
            }
            fetchPosts()
        } catch (e: Exception) {
            Log.e("POST_REPO", "Lỗi cập nhật tên người bán trên Supabase: ${e.message}", e)
        }
    }

    suspend fun searchPostsByImage(
        context: android.content.Context,
        queryUri: Uri,
        matchCount: Int = 20
    ): Result<List<MatchedPost>> {
        return try {
            val queryEmbedding = ImageEmbeddingUtils.extractEmbeddingFromUri(context, queryUri)
                ?: return Result.failure(Exception("Không thể đọc embedding từ ảnh."))

            val vectorString = ImageEmbeddingUtils.formatVectorForPgVector(queryEmbedding)
            val params = buildJsonObject {
                put("query_embedding", vectorString)
                put("match_count", matchCount)
            }
            val matches = SupabaseClient.client.postgrest.rpc(
                function = "match_posts",
                parameters = params
            ).decodeList<MatchedPost>()

            val reranked = matches.map { match ->
                val post = _posts.value.find { it.id == match.id }
                val postImageUrl = post?.imageUrl
                val postVector = ImageEmbeddingUtils.getOrFetchVectorForPost(context, postImageUrl)

                val hsvSim = if (postVector != null) {
                    ImageEmbeddingUtils.computeCosineSimilarity(queryEmbedding, postVector)
                } else {
                    match.similarity
                }

                val finalSim = (0.7 * match.similarity) + (0.3 * hsvSim)
                MatchedPost(match.id, finalSim)
            }.sortedByDescending { it.similarity }

            Result.success(reranked)
        } catch (e: Exception) {
            Log.e("POST_REPO", "Lỗi tìm kiếm bằng hình ảnh (match_posts): ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun searchPostsByImage(
        queryEmbedding: FloatArray,
        matchCount: Int = 20
    ): Result<List<MatchedPost>> {
        return try {
            val vectorString = ImageEmbeddingUtils.formatVectorForPgVector(queryEmbedding)
            val params = buildJsonObject {
                put("query_embedding", vectorString)
                put("match_count", matchCount)
            }
            val matches = SupabaseClient.client.postgrest.rpc(
                function = "match_posts",
                parameters = params
            ).decodeList<MatchedPost>()
            Result.success(matches)
        } catch (e: Exception) {
            Log.e("POST_REPO", "Lỗi tìm kiếm bằng hình ảnh (match_posts): ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun backfillMissingEmbeddings(force: Boolean = false): Int {
        return backfillMutex.withLock {
            if (!force && hasAttemptedBackfill) return@withLock 0
            hasAttemptedBackfill = true

            val candidates = _posts.value.filter { post ->
                post.id != null &&
                    post.embedding.isNullOrBlank() &&
                    !post.imageUrl.isNullOrBlank() &&
                    (post.imageUrl.startsWith("http://") || post.imageUrl.startsWith("https://"))
            }
            if (candidates.isEmpty()) return@withLock 0

            var updatedCount = 0
            for (post in candidates) {
                val postId = post.id ?: continue
                val imageUrl = post.imageUrl ?: continue
                try {
                    val vector = ImageEmbeddingUtils.extractEmbeddingFromUrl(imageUrl) ?: continue
                    val vectorString = ImageEmbeddingUtils.formatVectorForPgVector(vector)
                    SupabaseClient.client.postgrest["posts"].update({
                        set("embedding", vectorString)
                    }) {
                        filter { eq("id", postId) }
                    }
                    updatedCount++
                    Log.d("POST_REPO", "Đã backfill embedding cho bài đăng #$postId")
                } catch (e: Exception) {
                    Log.e("POST_REPO", "Lỗi backfill embedding bài #$postId: ${e.message}", e)
                }
            }

            if (updatedCount > 0) {
                fetchPosts()
            }
            updatedCount
        }
    }
}
