package com.openweibo.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class CachedFeed(
    val savedAtMillis: Long,
    val posts: List<WeiboPost>
)

/**
 * Lightweight per-UID local cache for the first page of the home timeline so
 * cold starts render immediately while fresh posts load in the background.
 */
class FeedCacheStore(context: Context) {

    private val cacheDir = File(context.applicationContext.cacheDir, "feed_cache")
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun load(uid: String): CachedFeed? = withContext(Dispatchers.IO) {
        val file = fileFor(uid)
        if (!file.isFile) return@withContext null
        runCatching {
            val raw = file.readText(Charsets.UTF_8)
            json.decodeFromString<CachedFeed>(raw)
        }.getOrNull()?.takeIf { it.posts.isNotEmpty() }
    }

    suspend fun save(uid: String, posts: List<WeiboPost>) = withContext(Dispatchers.IO) {
        if (posts.isEmpty()) return@withContext
        runCatching {
            cacheDir.mkdirs()
            val payload = CachedFeed(
                savedAtMillis = System.currentTimeMillis(),
                posts = posts.take(MAX_CACHED_POSTS)
            )
            fileFor(uid).writeText(json.encodeToString(payload), Charsets.UTF_8)
        }
    }

    fun clearAll() {
        runCatching {
            cacheDir.listFiles()?.forEach { it.delete() }
        }
    }

    private fun fileFor(uid: String): File {
        val safeUid = uid.filter { it.isLetterOrDigit() || it == '_' }.ifBlank { "default" }
        return File(cacheDir, "timeline_$safeUid.json")
    }

    companion object {
        private const val MAX_CACHED_POSTS = 40
    }
}
