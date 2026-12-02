package com.openweibo.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class SearchHistoryStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    private val _history = MutableStateFlow(loadStored())
    val history: StateFlow<List<String>> = _history.asStateFlow()

    fun add(query: String) {
        val cleaned = query.trim()
        if (cleaned.isBlank()) return
        val updated = (listOf(cleaned) + _history.value.filterNot { it == cleaned }).take(MAX_ITEMS)
        persist(updated)
    }

    fun remove(query: String) {
        val updated = _history.value.filterNot { it == query }
        persist(updated)
    }

    fun clear() {
        persist(emptyList())
    }

    private fun loadStored(): List<String> {
        val raw = prefs.getString(KEY_HISTORY, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
    }

    private fun persist(items: List<String>) {
        _history.value = items
        prefs.edit().putString(KEY_HISTORY, json.encodeToString(items)).apply()
    }

    companion object {
        private const val PREFS_NAME = "openweibo_search_history"
        private const val KEY_HISTORY = "queries"
        private const val MAX_ITEMS = 12
    }
}
