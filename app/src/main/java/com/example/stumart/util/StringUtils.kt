package com.example.stumart.util

import java.text.Normalizer
import java.util.Locale

private val DIACRITICS_REGEX = Regex("\\p{M}+")
private val WHITESPACE_REGEX = Regex("\\s+")

fun String.unaccent(): String {
    val decomposed = Normalizer.normalize(this, Normalizer.Form.NFD)
    return DIACRITICS_REGEX.replace(decomposed, "")
        .replace('đ', 'd')
        .replace('Đ', 'd')
        .lowercase(Locale.ROOT)
        .trim()
        .replace(WHITESPACE_REGEX, " ")
}
