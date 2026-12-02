package com.openweibo.app.data

import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebStorage
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import java.util.Locale

/**
 * Shared security helpers for scoping Weibo session credentials to trusted
 * first-party HTTPS domains and clearing WebView session state.
 */
object WeiboSecurity {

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
     * Clears WebView cookies and storage so no plaintext session copy remains
     * on disk after logout, session expiry, or handoff to encrypted SessionStore.
     */
    fun clearWebViewSession() {
        runCatching {
            val cookieManager = CookieManager.getInstance()
            cookieManager.removeAllCookies(null)
            cookieManager.flush()
        }
        runCatching {
            WebStorage.getInstance().deleteAllData()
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
