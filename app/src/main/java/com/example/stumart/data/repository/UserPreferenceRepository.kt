package com.example.stumart.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.stumart.data.supabase.Post
import com.example.stumart.util.unaccent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object UserPreferenceRepository {
    private const val PREF_NAME = "stumart_user_preferences"
    private const val KEY_SEARCH_HISTORY = "search_history"
    private const val KEY_VIEWED_CATEGORIES = "viewed_categories"
    private const val KEY_VIEWED_KEYWORDS = "viewed_keywords"

    private lateinit var prefs: SharedPreferences

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        loadFromPrefs()
    }

    private val _searchHistory = MutableStateFlow<List<String>>(emptyList())
    val searchHistory: StateFlow<List<String>> = _searchHistory.asStateFlow()

    private val _viewedCategories = MutableStateFlow<Map<String, Int>>(emptyMap())
    val viewedCategories: StateFlow<Map<String, Int>> = _viewedCategories.asStateFlow()

    private val _viewedKeywords = MutableStateFlow<Map<String, Int>>(emptyMap())
    val viewedKeywords: StateFlow<Map<String, Int>> = _viewedKeywords.asStateFlow()

    private fun loadFromPrefs() {
        try {
            val searchesJson = prefs.getString(KEY_SEARCH_HISTORY, null)
            if (!searchesJson.isNullOrBlank()) {
                val list = Json.decodeFromString<List<String>>(searchesJson)
                _searchHistory.value = list
            }

            val catsJson = prefs.getString(KEY_VIEWED_CATEGORIES, null)
            if (!catsJson.isNullOrBlank()) {
                val map = Json.decodeFromString<Map<String, Int>>(catsJson)
                _viewedCategories.value = map
            }

            val kwsJson = prefs.getString(KEY_VIEWED_KEYWORDS, null)
            if (!kwsJson.isNullOrBlank()) {
                val map = Json.decodeFromString<Map<String, Int>>(kwsJson)
                _viewedKeywords.value = map
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun saveToPrefs() {
        try {
            val editor = prefs.edit()
            editor.putString(KEY_SEARCH_HISTORY, Json.encodeToString(_searchHistory.value))
            editor.putString(KEY_VIEWED_CATEGORIES, Json.encodeToString(_viewedCategories.value))
            editor.putString(KEY_VIEWED_KEYWORDS, Json.encodeToString(_viewedKeywords.value))
            editor.apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun recordSearch(query: String) {
        if (query.isBlank()) return
        val clean = query.trim().lowercase()
        val current = _searchHistory.value.toMutableList()
        current.remove(clean)
        current.add(0, clean)
        if (current.size > 20) current.removeAt(current.size - 1)
        _searchHistory.value = current

        val kwMap = _viewedKeywords.value.toMutableMap()
        kwMap[clean] = (kwMap[clean] ?: 0) + 5

        // Tách từ khóa thành các từ đơn (VD: "áo thun nam" -> "ao", "thun", "nam")
        for (word in clean.unaccent().split(" ").filter { it.length > 1 }) {
            kwMap[word] = (kwMap[word] ?: 0) + 3
        }
        _viewedKeywords.value = kwMap
        saveToPrefs()
    }

    fun recordView(post: Post) {
        val cat = post.category?.trim() ?: "Khác"
        val catMap = _viewedCategories.value.toMutableMap()
        catMap[cat] = (catMap[cat] ?: 0) + 3
        _viewedCategories.value = catMap

        val kwMap = _viewedKeywords.value.toMutableMap()
        for (word in cat.unaccent().split(" ").filter { it.length > 1 }) {
            kwMap[word] = (kwMap[word] ?: 0) + 4
        }

        val titleWords = post.title.unaccent().split(" ").filter { it.length > 1 }
        for (word in titleWords) {
            kwMap[word] = (kwMap[word] ?: 0) + 3
        }
        _viewedKeywords.value = kwMap
        saveToPrefs()
    }

    /**
     * Tính điểm ưu tiên cá nhân hóa (Personalization Score) cho một bài đăng
     */
    fun calculatePersonalizationScore(post: Post): Double {
        val cat = post.category?.trim() ?: "Khác"
        val normCat = cat.unaccent()
        var catScore = (_viewedCategories.value[cat] ?: 0) * 4.0

        for ((kw, count) in _viewedKeywords.value) {
            if (normCat.contains(kw)) {
                catScore += count * 3.0
            }
        }

        val normTitle = post.title.unaccent()
        val normDesc = post.description.unaccent()

        var keywordScore = 0.0
        for ((kw, count) in _viewedKeywords.value) {
            if (normTitle.contains(kw)) {
                keywordScore += count * 5.0 // Tiêu đề khớp từ khóa được thưởng điểm cực cao
            } else if (normDesc.contains(kw)) {
                keywordScore += count * 2.0
            }
        }

        return catScore + keywordScore
    }
}
