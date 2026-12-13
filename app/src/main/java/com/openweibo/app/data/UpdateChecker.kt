package com.openweibo.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit

data class AppUpdate(
    val latestVersion: String,
    val currentVersion: String,
    val releaseNotes: String,
    val downloadUrl: String,
    val releasePageUrl: String
)

sealed interface UpdateCheckResult {
    data class Available(val update: AppUpdate) : UpdateCheckResult
    data class UpToDate(val currentVersion: String) : UpdateCheckResult
    data class Failed(val message: String) : UpdateCheckResult
}

class UpdateChecker(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS)
        .followSslRedirects(false)
        .build()

    fun currentVersionName(): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull()?.takeIf { it.isNotBlank() } ?: "0.0.0"

    suspend fun checkForUpdate(): UpdateCheckResult = withContext(Dispatchers.IO) {
        val current = currentVersionName()
        val request = Request.Builder()
            .url(LATEST_RELEASE_API)
            .get()
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "OpenWeibo/$current")
            .build()

        val response = try {
            client.newCall(request).execute()
        } catch (error: IOException) {
            return@withContext UpdateCheckResult.Failed("无法连接 GitHub 检查更新，请检查网络后重试")
        }

        response.use { res ->
            if (res.code == 404) {
                return@withContext UpdateCheckResult.UpToDate(current)
            }
            if (!res.isSuccessful) {
                return@withContext UpdateCheckResult.Failed("检查更新失败 (${res.code})")
            }
            val bodyText = runCatching { res.body.string() }.getOrDefault("")
            val root = runCatching { json.parseToJsonElement(bodyText) as? JsonObject }.getOrNull()
                ?: return@withContext UpdateCheckResult.Failed("更新信息解析失败")

            val tagName = root.str("tag_name")
            if (tagName.isBlank()) {
                return@withContext UpdateCheckResult.UpToDate(current)
            }
            if (!isNewerVersion(remote = tagName, current = current)) {
                return@withContext UpdateCheckResult.UpToDate(current)
            }

            val htmlUrl = root.str("html_url").ifBlank { RELEASES_PAGE_URL }
            val apkUrl = pickApkDownloadUrl(root["assets"] as? JsonArray)
            val candidateUrl = apkUrl ?: htmlUrl
            val safeDownloadUrl = candidateUrl.takeIf { isTrustedGitHubDownloadUrl(it) }
                ?: RELEASES_PAGE_URL
            val safeReleasePageUrl = htmlUrl.takeIf { isTrustedGitHubDownloadUrl(it) }
                ?: RELEASES_PAGE_URL

            UpdateCheckResult.Available(
                AppUpdate(
                    latestVersion = normalizeVersion(tagName),
                    currentVersion = normalizeVersion(current),
                    releaseNotes = root.str("body").trim(),
                    downloadUrl = safeDownloadUrl,
                    releasePageUrl = safeReleasePageUrl
                )
            )
        }
    }

    fun openDownloadInBrowser(url: String): Boolean {
        val target = url.trim()
        if (!isTrustedGitHubDownloadUrl(target)) return false
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(target)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun pickApkDownloadUrl(assets: JsonArray?): String? {
        if (assets == null) return null
        val apkAssets = assets.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val name = obj.str("name").lowercase(Locale.US)
            val url = obj.str("browser_download_url")
            if (name.endsWith(".apk") && isTrustedGitHubDownloadUrl(url)) name to url else null
        }
        return apkAssets.firstOrNull { (name, _) -> "debug" !in name }?.second
            ?: apkAssets.firstOrNull()?.second
    }

    private fun JsonObject.str(key: String): String =
        (this[key] as? JsonPrimitive)?.content?.takeIf { it != "null" }.orEmpty()

    companion object {
        const val RELEASES_PAGE_URL = "https://github.com/865988/OpenWeibo/releases"
        private const val LATEST_RELEASE_API =
            "https://api.github.com/repos/865988/OpenWeibo/releases/latest"

        private val TRUSTED_DOWNLOAD_HOSTS = listOf(
            "github.com",
            "objects.githubusercontent.com",
            "release-assets.githubusercontent.com",
            "gh-proxy.com"
        )

        fun proxyDownloadUrl(githubUrl: String): String {
            val trimmed = githubUrl.trim()
            if (!isTrustedGitHubDownloadUrl(trimmed)) return trimmed
            if (trimmed.startsWith("https://gh-proxy.com/", ignoreCase = true)) return trimmed
            return "https://gh-proxy.com/$trimmed"
        }

        fun normalizeVersion(raw: String): String =
            raw.trim().removePrefix("v").removePrefix("V")

        fun isNewerVersion(remote: String, current: String): Boolean =
            compareVersions(remote, current) > 0

        fun compareVersions(a: String, b: String): Int {
            val partsA = parseVersionParts(a)
            val partsB = parseVersionParts(b)
            val maxLen = maxOf(partsA.size, partsB.size)
            for (i in 0 until maxLen) {
                val va = partsA.getOrElse(i) { 0 }
                val vb = partsB.getOrElse(i) { 0 }
                if (va != vb) return va.compareTo(vb)
            }
            return 0
        }

        fun isTrustedGitHubDownloadUrl(url: String): Boolean {
            val parsed = url.trim().toHttpUrlOrNull() ?: return false
            if (!parsed.isHttps) return false
            val host = parsed.host.lowercase(Locale.US)
            return host in TRUSTED_DOWNLOAD_HOSTS
        }

        private fun parseVersionParts(raw: String): List<Int> {
            val core = normalizeVersion(raw).substringBefore('-').substringBefore('+')
            return core.split('.').map { it.toIntOrNull() ?: 0 }
        }
    }
}
