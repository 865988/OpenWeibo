package com.openweibo.app.data

import android.content.Context

/**
 * Persists unsent compose post drafts and per-post comment drafts locally so text
 * is not lost if the user switches apps or the process is reclaimed.
 */
class DraftStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun loadComposeDraft(): String =
        prefs.getString(KEY_COMPOSE_TEXT, "").orEmpty()

    fun saveComposeDraft(text: String) {
        if (text.isBlank()) {
            prefs.edit().remove(KEY_COMPOSE_TEXT).apply()
        } else {
            prefs.edit().putString(KEY_COMPOSE_TEXT, text).apply()
        }
    }

    fun clearComposeDraft() {
        prefs.edit().remove(KEY_COMPOSE_TEXT).apply()
    }

    fun loadCommentDraft(postId: String): String {
        if (postId.isBlank()) return ""
        return prefs.getString(KEY_COMMENT_PREFIX + postId, "").orEmpty()
    }

    fun saveCommentDraft(postId: String, text: String) {
        if (postId.isBlank()) return
        val key = KEY_COMMENT_PREFIX + postId
        if (text.isBlank()) {
            prefs.edit().remove(key).apply()
        } else {
            prefs.edit().putString(key, text).apply()
        }
    }

    fun clearCommentDraft(postId: String) {
        if (postId.isBlank()) return
        prefs.edit().remove(KEY_COMMENT_PREFIX + postId).apply()
    }

    companion object {
        private const val PREFS_NAME = "openweibo_drafts"
        private const val KEY_COMPOSE_TEXT = "compose_text"
        private const val KEY_COMMENT_PREFIX = "comment_"
    }
}
