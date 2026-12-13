package com.example.stumart.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.imageembedder.ImageEmbedder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.math.sqrt

object ImageEmbeddingUtils {
    const val VECTOR_DIMENSION = 1024
    private const val MODEL_ASSET_PATH = "mobilenet_v3_small.tflite"
    private const val SAMPLE_TARGET_SIZE = 224

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var embedder: ImageEmbedder? = null

    private val embedderLock = Any()
    private val embeddingCache = mutableMapOf<String, FloatArray>()

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    private fun getEmbedder(context: Context): ImageEmbedder {
        val resolvedContext = context.applicationContext
        appContext = resolvedContext
        return embedder ?: synchronized(embedderLock) {
            embedder ?: ImageEmbedder.createFromOptions(
                resolvedContext,
                ImageEmbedder.ImageEmbedderOptions.builder()
                    .setBaseOptions(
                        BaseOptions.builder()
                            .setModelAssetPath(MODEL_ASSET_PATH)
                            .build()
                    )
                    .setRunningMode(RunningMode.IMAGE)
                    .setL2Normalize(true)
                    .build()
            ).also { embedder = it }
        }
    }

    /**
     * Tính Cosine Similarity giữa 2 vector 1024 chiều (trả về từ 0.0 đến 1.0)
     */
    fun computeCosineSimilarity(v1: FloatArray, v2: FloatArray): Double {
        if (v1.size != v2.size || v1.isEmpty()) return 0.0
        var dot = 0.0
        var normA = 0.0
        var normB = 0.0
        for (i in v1.indices) {
            val a = v1[i].toDouble()
            val b = v2[i].toDouble()
            dot += a * b
            normA += a * a
            normB += b * b
        }
        if (normA <= 0.0 || normB <= 0.0) return 0.0
        return (dot / (sqrt(normA) * sqrt(normB))).coerceIn(0.0, 1.0)
    }

    /**
     * Lấy hoặc tính toán lưu bộ nhớ đệm vector 1024 chiều cho ảnh bài đăng
     */
    suspend fun getOrFetchVectorForPost(context: Context, imageUrl: String?): FloatArray? {
        if (imageUrl.isNullOrBlank()) return null
        embeddingCache[imageUrl]?.let { return it }

        val vector = if (imageUrl.startsWith("http://") || imageUrl.startsWith("https://")) {
            extractEmbeddingFromUrl(imageUrl, context)
        } else {
            try {
                val uri = Uri.parse(imageUrl)
                extractEmbeddingFromUri(context, uri)
            } catch (e: Exception) {
                null
            }
        }

        if (vector != null) {
            embeddingCache[imageUrl] = vector
        }
        return vector
    }

    /**
     * Đọc ảnh từ [uri] và trích xuất vector MobileNetV3 1024 chiều bằng MediaPipe ImageEmbedder.
     */
    suspend fun extractEmbeddingFromUri(context: Context, uri: Uri): FloatArray? =
        withContext(Dispatchers.Default) {
            var decodedBitmap: Bitmap? = null
            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

                val decodeOptions = BitmapFactory.Options().apply {
                    inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight)
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }

                decodedBitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOptions)
                } ?: return@withContext null

                extractEmbeddingFromBitmap(context, decodedBitmap)
            } catch (e: Exception) {
                Log.e("IMAGE_EMBEDDING", "Lỗi trích xuất embedding từ URI: ${e.message}", e)
                null
            } finally {
                decodedBitmap?.recycle()
            }
        }

    /**
     * Tải ảnh từ [imageUrl] (HTTP/HTTPS) và trích xuất vector MobileNetV3 1024 chiều.
     */
    suspend fun extractEmbeddingFromUrl(imageUrl: String, context: Context? = null): FloatArray? {
        val resolvedContext = context ?: appContext
        if (resolvedContext == null) {
            Log.e("IMAGE_EMBEDDING", "ImageEmbeddingUtils chưa được init(context)")
            return null
        }

        val bytes = withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(imageUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10_000
                    readTimeout = 10_000
                    instanceFollowRedirects = true
                }
                if (connection.responseCode in 200..299) {
                    connection.inputStream.use { it.readBytes() }
                } else {
                    null
                }
            } catch (e: Exception) {
                Log.e("IMAGE_EMBEDDING", "Lỗi tải ảnh từ URL: ${e.message}", e)
                null
            } finally {
                connection?.disconnect()
            }
        } ?: return null

        return withContext(Dispatchers.Default) {
            var decodedBitmap: Bitmap? = null
            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

                val decodeOptions = BitmapFactory.Options().apply {
                    inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight)
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }

                decodedBitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOptions)
                    ?: return@withContext null

                extractEmbeddingFromBitmap(resolvedContext, decodedBitmap)
            } catch (e: Exception) {
                Log.e("IMAGE_EMBEDDING", "Lỗi decode/nhúng ảnh từ URL: ${e.message}", e)
                null
            } finally {
                decodedBitmap?.recycle()
            }
        }
    }

    private fun extractEmbeddingFromBitmap(context: Context, decodedBitmap: Bitmap): FloatArray? {
        var workingBitmap: Bitmap = decodedBitmap
        var copiedBitmap: Bitmap? = null
        return try {
            if (decodedBitmap.config != Bitmap.Config.ARGB_8888) {
                copiedBitmap = decodedBitmap.copy(Bitmap.Config.ARGB_8888, false)
                workingBitmap = copiedBitmap ?: return null
            }

            val mpImage = BitmapImageBuilder(workingBitmap).build()
            val result = synchronized(embedderLock) {
                getEmbedder(context).embed(mpImage)
            }
            val rawVector = result.embeddingResult().embeddings().firstOrNull()?.floatEmbedding()
                ?: return null
            l2Normalize(rawVector)
        } catch (e: Exception) {
            Log.e("IMAGE_EMBEDDING", "Lỗi MediaPipe ImageEmbedder: ${e.message}", e)
            null
        } finally {
            copiedBitmap?.recycle()
        }
    }

    internal fun l2Normalize(vector: FloatArray): FloatArray {
        var sumSquares = 0.0
        for (value in vector) {
            sumSquares += value * value
        }
        val norm = sqrt(sumSquares).toFloat()
        if (norm <= 0f) return vector

        return FloatArray(vector.size) { index ->
            vector[index] / norm
        }
    }

    fun formatVectorForPgVector(vector: FloatArray): String {
        return vector.joinToString(separator = ",", prefix = "[", postfix = "]") { value ->
            String.format(Locale.US, "%.6f", value)
        }
    }

    private fun calculateInSampleSize(width: Int, height: Int): Int {
        var inSampleSize = 1
        if (height > SAMPLE_TARGET_SIZE || width > SAMPLE_TARGET_SIZE) {
            val halfHeight = height / 2
            val halfWidth = width / 2
            while ((halfHeight / inSampleSize) >= SAMPLE_TARGET_SIZE && (halfWidth / inSampleSize) >= SAMPLE_TARGET_SIZE) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }
}
