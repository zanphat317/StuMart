package com.example.stumart.data.repository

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
    private val _posts = MutableStateFlow<List<Post>>(emptyList())
    val posts: StateFlow<List<Post>> = _posts.asStateFlow()

    private val backfillMutex = Mutex()
    private var hasAttemptedBackfill = false

    init {
        // Khởi tạo danh sách mặc định nếu chưa lấy được dữ liệu mạng
        _posts.value = emptyList()
    }

    suspend fun fetchPosts() {
        try {
            val remotePosts = SupabaseClient.client.postgrest["posts"]
                .select()
                .decodeList<Post>()
            
            // Sắp xếp bài đăng MỚI NHẤT lên đầu tiên (ID giảm dần)
            val sortedPosts = remotePosts.sortedByDescending { it.id ?: Long.MAX_VALUE }
            _posts.value = sortedPosts
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    suspend fun createPost(post: Post) {
        // Đặt ngay bài vừa tạo lên đầu danh sách địa phương
        val currentList = _posts.value.filter { it.title != post.title }
        _posts.value = listOf(post) + currentList

        try {
            SupabaseClient.client.postgrest["posts"].insert(post)
            // Tải lại và sắp xếp lại bài từ Supabase
            fetchPosts()
        } catch (e: Exception) {
            Log.e("POST_REPO", "Lỗi khi đăng bài lên Supabase: ${e.message}", e)
        }
    }

    suspend fun updatePost(post: Post) {
        // Cập nhật ngay bài vừa sửa trong danh sách địa phương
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

    suspend fun deletePost(postId: Long) {
        _posts.value = _posts.value.filter { it.id != postId }
        try {
            SupabaseClient.client.postgrest["posts"].delete {
                filter { eq("id", postId) }
            }
            fetchPosts()
        } catch (e: Exception) {
            Log.e("POST_REPO", "Lỗi khi xóa bài đăng trên Supabase: ${e.message}", e)
        }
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

    /**
     * Tự động tính và cập nhật vector embedding (128 chiều) cho các bài đăng cũ chưa có embedding.
     */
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
