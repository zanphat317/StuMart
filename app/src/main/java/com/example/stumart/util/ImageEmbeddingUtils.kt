package com.example.stumart.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.math.sqrt

object ImageEmbeddingUtils {
    const val H_BINS = 8
    const val S_BINS = 4
    const val V_BINS = 4
    const val VECTOR_DIMENSION = H_BINS * S_BINS * V_BINS // 128

    private const val SAMPLE_TARGET_SIZE = 128
    private val embeddingCache = mutableMapOf<String, FloatArray>()

    /**
     * Tính Cosine Similarity giữa 2 vector 128 chiều (trả về từ 0.0 đến 1.0)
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
     * Lấy hoặc tính toán lưu bộ nhớ đệm vector 128 chiều cho ảnh bài đăng
     */
    suspend fun getOrFetchVectorForPost(context: Context, imageUrl: String?): FloatArray? {
        if (imageUrl.isNullOrBlank()) return null
        embeddingCache[imageUrl]?.let { return it }

        val vector = if (imageUrl.startsWith("http://") || imageUrl.startsWith("https://")) {
            extractEmbeddingFromUrl(imageUrl)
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
     * Đọc ảnh từ [uri], thu nhỏ về kích thước hợp lý rồi trích xuất vector histogram HSV 128 chiều.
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

                extractEmbeddingFromBitmap(decodedBitmap)
            } catch (e: Exception) {
                e.printStackTrace()
                null
            } finally {
                decodedBitmap?.recycle()
            }
        }

    /**
     * Tải ảnh từ [imageUrl] (HTTP/HTTPS) và trích xuất vector histogram HSV 128 chiều.
     */
    suspend fun extractEmbeddingFromUrl(imageUrl: String): FloatArray? {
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
                e.printStackTrace()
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

                extractEmbeddingFromBitmap(decodedBitmap)
            } catch (e: Exception) {
                e.printStackTrace()
                null
            } finally {
                decodedBitmap?.recycle()
            }
        }
    }

    private fun extractEmbeddingFromBitmap(decodedBitmap: Bitmap): FloatArray {
        var scaledBitmap: Bitmap? = null
        return try {
            val targetWidth: Int
            val targetHeight: Int
            if (decodedBitmap.width > SAMPLE_TARGET_SIZE || decodedBitmap.height > SAMPLE_TARGET_SIZE) {
                val scale = minOf(
                    SAMPLE_TARGET_SIZE.toFloat() / decodedBitmap.width,
                    SAMPLE_TARGET_SIZE.toFloat() / decodedBitmap.height
                )
                targetWidth = (decodedBitmap.width * scale).toInt().coerceAtLeast(1)
                targetHeight = (decodedBitmap.height * scale).toInt().coerceAtLeast(1)
                scaledBitmap = Bitmap.createScaledBitmap(decodedBitmap, targetWidth, targetHeight, true)
            } else {
                targetWidth = decodedBitmap.width
                targetHeight = decodedBitmap.height
            }

            val workingBitmap = scaledBitmap ?: decodedBitmap
            val pixels = IntArray(targetWidth * targetHeight)
            workingBitmap.getPixels(pixels, 0, targetWidth, 0, 0, targetWidth, targetHeight)

            computeHsvHistogramFromPixels(pixels)
        } finally {
            if (scaledBitmap != null && scaledBitmap != decodedBitmap) {
                scaledBitmap.recycle()
            }
        }
    }

    /**
     * Chuyển danh sách pixel ARGB sang không gian màu HSV, đếm tần suất vào 128 ô (8 H × 4 S × 4 V)
     * và chuẩn hóa L2 thành vector 128 chiều.
     */
    internal fun computeHsvHistogramFromPixels(pixels: IntArray): FloatArray {
        val histogram = FloatArray(VECTOR_DIMENSION)
        if (pixels.isEmpty()) return histogram

        for (argb in pixels) {
            val alpha = (argb ushr 24) and 0xFF
            if (alpha == 0) continue

            val r = ((argb ushr 16) and 0xFF) / 255f
            val g = ((argb ushr 8) and 0xFF) / 255f
            val b = (argb and 0xFF) / 255f

            val max = maxOf(r, g, b)
            val min = minOf(r, g, b)
            val delta = max - min

            val v = max
            val s = if (max == 0f) 0f else delta / max
            var h = when {
                delta == 0f -> 0f
                max == r -> 60f * (((g - b) / delta) % 6f)
                max == g -> 60f * (((b - r) / delta) + 2f)
                else -> 60f * (((r - g) / delta) + 4f)
            }
            if (h < 0f) h += 360f
            if (h >= 360f) h %= 360f

            val hBin = ((h / 360f) * H_BINS).toInt().coerceIn(0, H_BINS - 1)
            val sBin = (s * S_BINS).toInt().coerceIn(0, S_BINS - 1)
            val vBin = (v * V_BINS).toInt().coerceIn(0, V_BINS - 1)

            val binIndex = hBin * (S_BINS * V_BINS) + sBin * V_BINS + vBin
            histogram[binIndex] += 1f
        }

        return l2Normalize(histogram)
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
