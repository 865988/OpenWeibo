package com.openweibo.app.data

import android.content.Context
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebSettings
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import java.util.Locale

/**
 * Shared security helpers for scoping Weibo session credentials to trusted
 * first-party HTTPS domains, persisting refreshed cookies, and clearing
 * sensitive WebView auth cookies while preserving device fingerprint storage.
 */
object WeiboSecurity {

    const val FALLBACK_MOBILE_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 16) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/136.0.0.0 Mobile Safari/537.36"

    private val TRUSTED_COOKIE_DOMAINS = listOf(
        "weibo.com",
        "weibo.cn",
        "weibocdn.com",
        "sina.com.cn",
        "sina.cn",
        "sinaimg.cn",
        "sinaedge.com"
    )

    private val TRUSTED_LOGIN_DOMAINS = listOf(
        "weibo.com",
        "weibo.cn",
        "weibocdn.com",
        "sina.com.cn",
        "sina.cn",
        "sina.com",
        "sinajs.cn",
        "sinaimg.cn"
    )

    private val SENSITIVE_AUTH_COOKIE_NAMES = listOf(
        "SUB",
        "SUBP",
        "SSOLoginState",
        "ALF",
        "SCF",
        "MLOGIN",
        "XSRF-TOKEN",
        "WEIBOCN_FROM",
        "M_WEIBOCN_PARAMS"
    )

    private val AUTH_COOKIE_ORIGINS = listOf(
        "https://m.weibo.cn" to ".weibo.cn",
        "https://weibo.cn" to ".weibo.cn",
        "https://weibo.com" to ".weibo.com",
        "https://passport.weibo.com" to ".weibo.com",
        "https://login.sina.com.cn" to ".sina.com.cn"
    )

    private val PROTECTED_SESSION_COOKIES = setOf("sub", "subp", "ssologinstate")

    fun resolveDefaultMobileUserAgent(context: Context): String {
        val raw = runCatching { WebSettings.getDefaultUserAgent(context) }.getOrNull().orEmpty().trim()
        return stripWebViewMarker(raw).ifBlank { FALLBACK_MOBILE_USER_AGENT }
    }

    fun stripWebViewMarker(userAgent: String): String {
        if (userAgent.isBlank()) return ""
        return userAgent
            .replace("; wv)", ")")
            .replace("; wv;", ";")
            .replace(" Version/4.0 ", " ")
            .replace(Regex("\\s{2,}"), " ")
            .trim()
    }

    fun isTrustedWeiboCookieUrl(url: HttpUrl): Boolean =
        url.isHttps && isTrustedHost(url.host, TRUSTED_COOKIE_DOMAINS)

    fun isTrustedWeiboCookieUrl(url: String): Boolean {
        val parsed = url.trim().toHttpUrlOrNull() ?: return false
        return isTrustedWeiboCookieUrl(parsed)
    }

    fun isTrustedLoginNavigationUrl(uri: Uri?): Boolean {
        if (uri == null) return false
        if (uri.toString().equals("about:blank", ignoreCase = true)) return true
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        return isTrustedHost(uri.host, TRUSTED_LOGIN_DOMAINS)
    }

    /**
     * Merges `Set-Cookie` response headers into an existing `Cookie` header string so
     * server-refreshed session and XSRF cookies persist across requests.
     */
    fun mergeCookies(existing: String, setCookieHeaders: List<String>): String {
        if (setCookieHeaders.isEmpty()) return existing
        val ordered = LinkedHashMap<String, String>()
        existing.split(';').forEach { part ->
            val trimmed = part.trim()
            val eq = trimmed.indexOf('=')
            if (eq > 0) {
                val name = trimmed.substring(0, eq).trim()
                val value = trimmed.substring(eq + 1).trim()
                if (name.isNotEmpty() && value.isNotEmpty()) {
                    ordered[name] = value
                }
            }
        }
        var changed = false
        setCookieHeaders.forEach { header ->
            val segments = header.split(';')
            val pair = segments.firstOrNull()?.trim().orEmpty()
            val eq = pair.indexOf('=')
            if (eq <= 0) return@forEach
            val name = pair.substring(0, eq).trim()
            val value = pair.substring(eq + 1).trim()
            if (name.isEmpty()) return@forEach
            val isDeleting = value.isEmpty() ||
                value.equals("deleted", ignoreCase = true) ||
                segments.drop(1).any { attr ->
                    val clean = attr.trim().lowercase(Locale.US)
                    clean == "max-age=0" || clean.startsWith("max-age=-")
                }
            if (isDeleting) {
                if (name.lowercase(Locale.US) !in PROTECTED_SESSION_COOKIES && ordered.remove(name) != null) {
                    changed = true
                }
            } else if (ordered[name] != value) {
                ordered[name] = value
                changed = true
            }
        }
        if (!changed) return existing
        return ordered.entries.joinToString("; ") { (k, v) -> "$k=$v" }
    }

    fun extractCookieValue(cookies: String, name: String): String {
        cookies.split(';').forEach { part ->
            val trimmed = part.trim()
            val eq = trimmed.indexOf('=')
            if (eq > 0 && trimmed.substring(0, eq).trim().equals(name, ignoreCase = true)) {
                return trimmed.substring(eq + 1).trim()
            }
        }
        return ""
    }

    /**
     * Network interceptor that strips sensitive Weibo credentials if a request
     * (including any HTTP redirect hop) targets a non-HTTPS or non-Weibo host.
     */
    fun credentialScopingNetworkInterceptor(): Interceptor = Interceptor { chain ->
        val request = chain.request()
        if (isTrustedWeiboCookieUrl(request.url)) {
            chain.proceed(request)
        } else {
            val sanitized = request.newBuilder()
                .removeHeader("Cookie")
                .removeHeader("X-XSRF-TOKEN")
                .removeHeader("X-Up-Auth")
                .build()
            chain.proceed(sanitized)
        }
    }

    /**
     * Clears sensitive Weibo login cookies from WebView so no plaintext session copy
     * remains on disk after login handoff or logout, while keeping WebStorage and
     * non-sensitive device trust identifiers intact to reduce repeated login CAPTCHAs.
     */
    fun clearWebViewSession() {
        runCatching {
            val cookieManager = CookieManager.getInstance()
            AUTH_COOKIE_ORIGINS.forEach { (origin, domain) ->
                SENSITIVE_AUTH_COOKIE_NAMES.forEach { name ->
                    cookieManager.setCookie(origin, "$name=; Max-Age=0; Path=/; Secure")
                    cookieManager.setCookie(origin, "$name=; Max-Age=0; Path=/; Domain=$domain; Secure")
                }
            }
            cookieManager.flush()
        }
    }

    private fun isTrustedHost(host: String?, allowedSuffixes: List<String>): Boolean {
        val normalized = host?.trim()?.lowercase(Locale.US)?.trimEnd('.') ?: return false
        if (normalized.isEmpty()) return false
        return allowedSuffixes.any { suffix ->
            normalized == suffix || normalized.endsWith(".$suffix")
        }
    }
}
