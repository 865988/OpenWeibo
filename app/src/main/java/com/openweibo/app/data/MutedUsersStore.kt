package com.openweibo.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Local store for user UIDs muted from the timeline via the post overflow menu.
 */
class MutedUsersStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    private val _mutedUids = MutableStateFlow(load())
    val mutedUids: StateFlow<Set<String>> = _mutedUids.asStateFlow()

    fun mute(uid: String) {
        val clean = uid.trim()
        if (clean.isEmpty()) return
        val next = _mutedUids.value + clean
        prefs.edit().putStringSet(KEY_UIDS, next).apply()
        _mutedUids.value = next
    }

    fun clearAll() {
        prefs.edit().remove(KEY_UIDS).apply()
        _mutedUids.value = emptySet()
    }

    private fun load(): Set<String> =
        prefs.getStringSet(KEY_UIDS, emptySet())?.toSet() ?: emptySet()

    companion object {
        private const val PREFS_NAME = "openweibo_muted_users"
        private const val KEY_UIDS = "muted_uids"
    }
}
