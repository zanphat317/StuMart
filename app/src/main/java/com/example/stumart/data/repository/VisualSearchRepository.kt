package com.example.stumart.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.Log
import com.example.stumart.BuildConfig
import com.example.stumart.data.supabase.MatchedPost
import com.example.stumart.data.supabase.Post
import com.example.stumart.util.ImageEmbeddingUtils
import com.example.stumart.util.unaccent
import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.ByteArrayOutputStream

@Serializable
data class GeminiAnalysisResult(
    @SerialName("detected_name") val detectedName: String? = null,
    val category: String? = null,
    val keywords: List<String> = emptyList(),
)

data class VisualSearchResult(
    val analysis: GeminiAnalysisResult,
    val matches: List<MatchedPost>
)

@Serializable
private data class GeminiPart(
    val text: String? = null
)

@Serializable
private data class GeminiContent(
    val parts: List<GeminiPart> = emptyList()
)

@Serializable
private data class GeminiCandidate(
    val content: GeminiContent? = null
)

@Serializable
private data class GeminiResponse(
    val candidates: List<GeminiCandidate> = emptyList()
)

object VisualSearchRepository {

    private val ktorClient by lazy {
        HttpClient(Android) {
            engine {
                connectTimeout = 15_000
                socketTimeout = 30_000
            }
        }
    }

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    /**
     * Nén ảnh về kích thước tối đa 800px (JPEG 80%) và chuyển sang dạng chuỗi Base64
     */
    fun uriToBase64Jpeg(context: Context, uri: Uri): String? {
        return try {
            val inputStream = context.contentResolver.openInputStream(uri) ?: return null
            val bitmap = BitmapFactory.decodeStream(inputStream) ?: return null
            inputStream.close()

            val maxDimension = 800
            val scale = (maxDimension.toFloat() / bitmap.width).coerceAtMost(maxDimension.toFloat() / bitmap.height)
            val resizedBitmap = if (scale < 1.0f) {
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * scale).toInt(),
                    (bitmap.height * scale).toInt(),
                    true
                )
            } else {
                bitmap
            }

            val outputStream = ByteArrayOutputStream()
            resizedBitmap.compress(Bitmap.CompressFormat.JPEG, 80, outputStream)
            val bytes = outputStream.toByteArray()
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (e: Exception) {
            Log.e("VISUAL_SEARCH", "Lỗi nén ảnh và chuyển mã Base64: ${e.message}", e)
            null
        }
    }

    /**
     * Gọi Google Gemini REST API để phân tích nhận diện ảnh
     */
    suspend fun analyzeImageWithGemini(context: Context, imageUri: Uri): Result<GeminiAnalysisResult> {
        return withContext(Dispatchers.IO) {
            try {
                val base64Image = uriToBase64Jpeg(context, imageUri)
                    ?: return@withContext Result.failure(Exception("Không thể đọc và nén ảnh từ thư viện."))

                val apiKey = BuildConfig.GEMINI_API_KEY
                val isOAuthToken = apiKey.startsWith("AQ.") || apiKey.startsWith("ya29.") || apiKey.length > 40

                val promptText = """
                    Bạn là chuyên gia phân tích hình ảnh sản phẩm cho ứng dụng mua bán sinh viên StuMart.
                    Hãy nhìn vào hình ảnh và nhận diện chính xác tên món đồ, danh mục tương ứng và từ khóa liên quan.
                    Hãy trả về DUY NHẤT một chuỗi JSON thuần (KHÔNG DÙNG MARKDOWN ```json, KHÔNG THÊM BẤT KỲ LỜI GIẢI THÍCH NÀO KHÁC) theo cấu trúc:
                    {
                      "detected_name": "Tên ngắn gọn của sản phẩm bằng tiếng Việt (VD: Giày thể thao, Bột giặt Omo, Sách giáo trình)",
                      "category": "Tên danh mục phù hợp nhất trong app (Sách / Giáo trình, Đồ điện tử, Thời trang, Đồ dùng KTX, Giải trí, Khác)",
                      "keywords": ["từ khóa 1", "từ khóa 2", "từ khóa 3"]
                    }
                """.trimIndent()

                val requestPayload = buildJsonObject {
                    put("contents", buildJsonArray {
                        add(buildJsonObject {
                            put("parts", buildJsonArray {
                                add(buildJsonObject {
                                    put("text", promptText)
                                })
                                add(buildJsonObject {
                                    put("inline_data", buildJsonObject {
                                        put("mime_type", "image/jpeg")
                                        put("data", base64Image)
                                    })
                                })
                            })
                        })
                    })
                }

                val endpointsToTry = listOf(
                    "https://generativelanguage.googleapis.com/v1beta/models/gemini-1.5-flash:generateContent?key=$apiKey",
                    "https://generativelanguage.googleapis.com/v1/models/gemini-1.5-flash:generateContent?key=$apiKey",
                    "https://generativelanguage.googleapis.com/v1beta/models/gemini-1.5-flash-latest:generateContent?key=$apiKey",
                    "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash-exp:generateContent?key=$apiKey",
                    "https://generativelanguage.googleapis.com/v1beta/models/gemini-1.5-pro:generateContent?key=$apiKey"
                )

                var lastException: Exception? = null
                var rawText: String? = null

                for (url in endpointsToTry) {
                    try {
                        val response: HttpResponse = ktorClient.post(url) {
                            contentType(ContentType.Application.Json)
                            if (isOAuthToken) {
                                header("Authorization", "Bearer $apiKey")
                            }
                            setBody(requestPayload.toString())
                        }
                        val responseText = response.bodyAsText()
                        Log.d("VISUAL_SEARCH", "Phản hồi từ Gemini API ($url): $responseText")

                        if (response.status.value in 200..299) {
                            val geminiResp = json.decodeFromString<GeminiResponse>(responseText)
                            val extractedText = geminiResp.candidates.firstOrNull()?.content?.parts?.firstOrNull()?.text
                            if (!extractedText.isNullOrBlank()) {
                                rawText = extractedText
                                break
                            }
                        }
                    } catch (e: Exception) {
                        Log.w("VISUAL_SEARCH", "Endpoint $url thử thất bại: ${e.message}")
                        lastException = e
                    }
                }

                if (rawText.isNullOrBlank()) {
                    return@withContext Result.failure(lastException ?: Exception("Gemini API không trả về kết quả nhận diện."))
                }

                val cleanJson = rawText
                    .replace("```json", "")
                    .replace("```", "")
                    .trim()

                val result = json.decodeFromString<GeminiAnalysisResult>(cleanJson)
                Result.success(result)
            } catch (e: Exception) {
                Log.e("VISUAL_SEARCH", "Lỗi phân tích Gemini: ${e.message}", e)
                Result.failure(e)
            }
        }
    }

    /**
     * So sánh trực tiếp tính tương đồng vector hình ảnh (HSV Histogram 128 chiều).
     */
    suspend fun searchPostsByOnDeviceVisualSimilarity(
        context: Context,
        imageUri: Uri,
        allPosts: List<Post>,
        minSimilarityThreshold: Double = 0.0
    ): List<MatchedPost> {
        val queryVector = ImageEmbeddingUtils.extractEmbeddingFromUri(context, imageUri)
            ?: return allPosts.mapNotNull { it.id }.map { MatchedPost(it, 0.5) }

        val results = mutableListOf<MatchedPost>()

        for (post in allPosts) {
            val postId = post.id ?: continue
            val postVector = ImageEmbeddingUtils.getOrFetchVectorForPost(context, post.imageUrl)
            val sim = if (postVector != null) {
                ImageEmbeddingUtils.computeCosineSimilarity(queryVector, postVector)
            } else {
                0.40
            }

            results.add(MatchedPost(postId, sim.coerceAtLeast(0.05)))
        }

        return results.sortedByDescending { it.similarity }
    }

    /**
     * Phân tích ảnh qua Gemini và truy vấn xếp hạng các bài đăng khớp nhất trong bảng posts.
     */
    suspend fun analyzeAndSearchPosts(
        context: Context,
        imageUri: Uri,
        allPosts: List<Post>
    ): Result<VisualSearchResult> {
        // 1. Luôn tính toán độ tương đồng hình ảnh trên thiết bị làm nền tảng
        val visualMatches = searchPostsByOnDeviceVisualSimilarity(context, imageUri, allPosts, minSimilarityThreshold = 0.0)
        val visualSimMap = visualMatches.associate { it.id to it.similarity }

        // 2. Thử phân tích qua Gemini AI
        val analysisResult = analyzeImageWithGemini(context, imageUri)
        val analysis = analysisResult.getOrNull()

        val detected = analysis?.detectedName ?: ""
        val category = analysis?.category ?: ""
        val keywords = analysis?.keywords ?: emptyList()

        // Nếu Gemini lỗi hoặc trả về rỗng / "Sản phẩm", trả về trực tiếp kết quả visual similarity trên thiết bị
        if (detected.isBlank() || detected == "Sản phẩm" || detected.contains("tương tự", ignoreCase = true) || analysisResult.isFailure) {
            val fallbackAnalysis = GeminiAnalysisResult(
                detectedName = "Sản phẩm tương tự",
                category = category.ifBlank { "Tất cả" },
                keywords = keywords
            )
            return Result.success(VisualSearchResult(analysis = fallbackAnalysis, matches = visualMatches))
        }

        val normDetected = detected.unaccent()
        val normCategory = category.unaccent()
        val normKeywords = keywords.map { it.unaccent() }.filter { it.length > 1 }
        val detectedWords = normDetected.split(" ").filter { it.length > 1 }

        val scoredList = mutableListOf<Pair<Long, Double>>()

        for (post in allPosts) {
            val postId = post.id ?: continue
            val normTitle = post.title.unaccent()
            val normDesc = post.description.unaccent()
            val normPostCat = (post.category ?: "").unaccent()

            var textScore = 0.0
            if (normTitle.contains(normDetected) || normDetected.contains(normTitle)) {
                textScore += 0.85
            } else if (detectedWords.isNotEmpty()) {
                val matchedWords = detectedWords.count { normTitle.contains(it) || normDesc.contains(it) }
                if (matchedWords > 0) {
                    textScore += (matchedWords.toDouble() / detectedWords.size) * 0.7
                }
            }

            for (kw in normKeywords) {
                if (normTitle.contains(kw) || normDesc.contains(kw)) {
                    textScore += 0.3
                }
            }

            if (normCategory.isNotBlank() && (normPostCat.contains(normCategory) || normCategory.contains(normPostCat))) {
                textScore += 0.25
            }

            val visualSim = visualSimMap[postId] ?: 0.5
            // Hybrid score: 40% text semantic + 60% visual feature similarity
            val finalScore = if (textScore > 0.0) {
                (textScore.coerceIn(0.0, 1.0) * 0.4) + (visualSim * 0.6)
            } else {
                visualSim
            }

            scoredList.add(postId to finalScore.coerceIn(0.05, 0.99))
        }

        val matches = scoredList
            .sortedByDescending { it.second }
            .map { MatchedPost(it.first, it.second) }

        val finalMatches = if (matches.isNotEmpty()) matches else visualMatches
        val safeAnalysis = analysis ?: GeminiAnalysisResult(
            detectedName = detected.ifBlank { "Sản phẩm tương tự" },
            category = category.ifBlank { "Tất cả" },
            keywords = keywords
        )
        return Result.success(VisualSearchResult(analysis = safeAnalysis, matches = finalMatches))
    }
}
