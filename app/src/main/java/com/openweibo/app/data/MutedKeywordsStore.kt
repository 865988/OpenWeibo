package com.openweibo.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Local store for muted keywords / topics filtered out from the timeline feed.
 */
class MutedKeywordsStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )
    private val json = Json { ignoreUnknownKeys = true }

    private val _keywords = MutableStateFlow(load())
    val keywords: StateFlow<List<String>> = _keywords.asStateFlow()

    fun add(keyword: String): Boolean {
        val clean = keyword.trim()
        if (clean.isEmpty()) return false
        val current = _keywords.value
        if (current.any { it.equals(clean, ignoreCase = true) }) return false
        val next = (listOf(clean) + current).take(MAX_KEYWORDS)
        save(next)
        _keywords.value = next
        return true
    }

    fun remove(keyword: String) {
        val next = _keywords.value.filterNot { it.equals(keyword, ignoreCase = true) }
        save(next)
        _keywords.value = next
    }

    fun clearAll() {
        prefs.edit().remove(KEY_KEYWORDS).apply()
        _keywords.value = emptyList()
    }

    fun matches(post: WeiboPost, keywords: List<String> = _keywords.value): Boolean {
        if (keywords.isEmpty()) return false
        return keywords.any { kw ->
            kw.isNotBlank() && (
                post.text.contains(kw, ignoreCase = true) ||
                    post.user.screenName.contains(kw, ignoreCase = true) ||
                    post.retweet?.text?.contains(kw, ignoreCase = true) == true ||
                    post.retweet?.user?.screenName?.contains(kw, ignoreCase = true) == true
                )
        }
    }

    private fun save(list: List<String>) {
        prefs.edit().putString(KEY_KEYWORDS, json.encodeToString(list)).apply()
    }

    private fun load(): List<String> {
        val raw = prefs.getString(KEY_KEYWORDS, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<String>>(raw) }
            .getOrDefault(emptyList())
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
    }

    companion object {
        private const val PREFS_NAME = "openweibo_muted_keywords"
        private const val KEY_KEYWORDS = "keywords_json"
        private const val MAX_KEYWORDS = 100
    }
}
