package com.openweibo.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class HistoryStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val _items = MutableStateFlow(loadStored())
    val items: StateFlow<List<WeiboPost>> = _items.asStateFlow()

    fun record(post: WeiboPost) {
        val key = post.id.ifBlank { post.bid }
        if (key.isBlank()) return
        val updated = (listOf(post) + _items.value.filterNot {
            it.id.ifBlank { it.bid } == key
        }).take(MAX_ITEMS)
        persist(updated)
    }

    fun clear() {
        persist(emptyList())
    }

    private fun loadStored(): List<WeiboPost> {
        val raw = prefs.getString(KEY_ITEMS, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<WeiboPost>>(raw) }.getOrDefault(emptyList())
    }

    private fun persist(posts: List<WeiboPost>) {
        _items.value = posts
        runCatching {
            prefs.edit().putString(KEY_ITEMS, json.encodeToString(posts)).apply()
        }
    }

    companion object {
        private const val PREFS_NAME = "openweibo_browsing_history"
        private const val KEY_ITEMS = "viewed_posts"
        private const val MAX_ITEMS = 50
    }
}
