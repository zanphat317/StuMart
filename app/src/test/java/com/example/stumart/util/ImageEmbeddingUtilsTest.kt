package com.example.stumart.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

class ImageEmbeddingUtilsTest {

    private fun argb(r: Int, g: Int, b: Int, a: Int = 255): Int {
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }

    @Test
    fun computeHsvHistogram_returns128DimL2NormalizedVector() {
        val pixels = IntArray(100) { index ->
            if (index < 60) argb(255, 0, 0) else argb(0, 0, 255)
        }

        val embedding = ImageEmbeddingUtils.computeHsvHistogramFromPixels(pixels)
        assertEquals(128, embedding.size)

        val l2Norm = sqrt(embedding.sumOf { (it * it).toDouble() })
        assertEquals(1.0, l2Norm, 1e-4)
    }

    @Test
    fun computeHsvHistogram_sameColorProducesCosineSimilarityOfOne() {
        val redA = IntArray(16) { argb(240, 20, 20) }
        val redB = IntArray(64) { argb(240, 20, 20) }
        val blue = IntArray(16) { argb(20, 20, 240) }

        val vecRedA = ImageEmbeddingUtils.computeHsvHistogramFromPixels(redA)
        val vecRedB = ImageEmbeddingUtils.computeHsvHistogramFromPixels(redB)
        val vecBlue = ImageEmbeddingUtils.computeHsvHistogramFromPixels(blue)

        val simSame = vecRedA.zip(vecRedB).sumOf { (a, b) -> (a * b).toDouble() }
        val simDiff = vecRedA.zip(vecBlue).sumOf { (a, b) -> (a * b).toDouble() }

        assertEquals(1.0, simSame, 1e-4)
        assertTrue(simSame > simDiff)
        assertEquals(0.0, simDiff, 1e-4)
    }

    @Test
    fun formatVectorForPgVector_formatsBracketed128FloatStringWithDots() {
        val vector = FloatArray(128) { if (it == 0) 0.5f else 0f }
        val formatted = ImageEmbeddingUtils.formatVectorForPgVector(vector)

        assertTrue(formatted.startsWith("[0.500000,"))
        assertTrue(formatted.endsWith("0.000000]"))
        assertEquals(128, formatted.removeSurrounding("[", "]").split(",").size)
    }
}
