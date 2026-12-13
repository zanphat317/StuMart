package com.example.stumart.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

class ImageEmbeddingUtilsTest {

    @Test
    fun vectorDimension_is1024ForMobileNetV3() {
        assertEquals(1024, ImageEmbeddingUtils.VECTOR_DIMENSION)
    }

    @Test
    fun l2Normalize_producesUnitLengthVector() {
        val raw = FloatArray(ImageEmbeddingUtils.VECTOR_DIMENSION) { if (it % 2 == 0) 3f else 4f }
        val normalized = ImageEmbeddingUtils.l2Normalize(raw)

        assertEquals(1024, normalized.size)
        val l2Norm = sqrt(normalized.sumOf { (it * it).toDouble() })
        assertEquals(1.0, l2Norm, 1e-4)
    }

    @Test
    fun computeCosineSimilarity_identicalVsOrthogonalVectors() {
        val v1 = FloatArray(ImageEmbeddingUtils.VECTOR_DIMENSION) { if (it < 512) 1f else 0f }
        val v2 = FloatArray(ImageEmbeddingUtils.VECTOR_DIMENSION) { if (it < 512) 2f else 0f }
        val v3 = FloatArray(ImageEmbeddingUtils.VECTOR_DIMENSION) { if (it >= 512) 1f else 0f }

        val simSame = ImageEmbeddingUtils.computeCosineSimilarity(v1, v2)
        val simDiff = ImageEmbeddingUtils.computeCosineSimilarity(v1, v3)

        assertEquals(1.0, simSame, 1e-4)
        assertEquals(0.0, simDiff, 1e-4)
        assertTrue(simSame > simDiff)
    }

    @Test
    fun formatVectorForPgVector_formatsBracketed1024FloatStringWithDots() {
        val vector = FloatArray(ImageEmbeddingUtils.VECTOR_DIMENSION) { if (it == 0) 0.5f else 0f }
        val formatted = ImageEmbeddingUtils.formatVectorForPgVector(vector)

        assertTrue(formatted.startsWith("[0.500000,"))
        assertTrue(formatted.endsWith("0.000000]"))
        assertEquals(1024, formatted.removeSurrounding("[", "]").split(",").size)
    }
}
