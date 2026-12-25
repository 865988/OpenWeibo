package com.openweibo.app.data

import okhttp3.Interceptor
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeiboSecurityTest {

    @Test
    fun trustedWeiboCookieUrlsAreAccepted() {
        assertTrue(WeiboSecurity.isTrustedWeiboCookieUrl("https://weibo.com/ajax/statuses/update"))
        assertTrue(WeiboSecurity.isTrustedWeiboCookieUrl("https://m.weibo.cn/api/config"))
        assertTrue(WeiboSecurity.isTrustedWeiboCookieUrl("https://f.video.weibocdn.com/test.mp4"))
        assertTrue(WeiboSecurity.isTrustedWeiboCookieUrl("https://wx1.sinaimg.cn/large/abc.jpg"))
        assertTrue(WeiboSecurity.isTrustedWeiboCookieUrl("https://login.sina.com.cn/sso/login.php"))
    }

    @Test
    fun untrustedAndCleartextUrlsAreRejected() {
        assertFalse(WeiboSecurity.isTrustedWeiboCookieUrl("http://weibo.com/"))
        assertFalse(WeiboSecurity.isTrustedWeiboCookieUrl("http://m.weibo.cn/api/config"))
        assertFalse(WeiboSecurity.isTrustedWeiboCookieUrl("https://evilweibo.com/steal"))
        assertFalse(WeiboSecurity.isTrustedWeiboCookieUrl("https://weibo.com.evil.com/steal"))
        assertFalse(WeiboSecurity.isTrustedWeiboCookieUrl("https://example.com/video.mp4"))
        assertFalse(WeiboSecurity.isTrustedWeiboCookieUrl("not-a-url"))
    }

    @Test
    fun credentialScopingInterceptorPreservesHeadersOnTrustedHost() {
        val interceptor = WeiboSecurity.credentialScopingNetworkInterceptor()
        val request = Request.Builder()
            .url("https://m.weibo.cn/api/config")
            .header("Cookie", "SUB=secret")
            .header("X-XSRF-TOKEN", "tok123")
            .header("X-Up-Auth", "auth456")
            .build()

        var forwarded: Request? = null
        interceptor.intercept(fakeChain(request) { forwarded = it })

        assertEquals("SUB=secret", forwarded?.header("Cookie"))
        assertEquals("tok123", forwarded?.header("X-XSRF-TOKEN"))
        assertEquals("auth456", forwarded?.header("X-Up-Auth"))
    }

    @Test
    fun credentialScopingInterceptorStripsHeadersOnUntrustedHost() {
        val interceptor = WeiboSecurity.credentialScopingNetworkInterceptor()
        val request = Request.Builder()
            .url("https://cdn.thirdparty.example/video.mp4")
            .header("Cookie", "SUB=secret")
            .header("X-XSRF-TOKEN", "tok123")
            .header("X-Up-Auth", "auth456")
            .header("Referer", "https://weibo.com/")
            .build()

        var forwarded: Request? = null
        interceptor.intercept(fakeChain(request) { forwarded = it })

        assertNull(forwarded?.header("Cookie"))
        assertNull(forwarded?.header("X-XSRF-TOKEN"))
        assertNull(forwarded?.header("X-Up-Auth"))
        assertEquals("https://weibo.com/", forwarded?.header("Referer"))
    }

    @Test
    fun mergeCookiesUpdatesRefreshedTokensAndProtectsCoreSession() {
        val initial = "SUB=abc123; XSRF-TOKEN=old; MLOGIN=1"
        val merged = WeiboSecurity.mergeCookies(
            existing = initial,
            setCookieHeaders = listOf(
                "XSRF-TOKEN=newtok; Path=/; Secure",
                "WEIBOCN_FROM=1110006030; Path=/",
                "SUB=deleted; Max-Age=0; Path=/"
            )
        )
        assertEquals("abc123", WeiboSecurity.extractCookieValue(merged, "SUB"))
        assertEquals("newtok", WeiboSecurity.extractCookieValue(merged, "XSRF-TOKEN"))
        assertEquals("1110006030", WeiboSecurity.extractCookieValue(merged, "WEIBOCN_FROM"))
        assertEquals("1", WeiboSecurity.extractCookieValue(merged, "MLOGIN"))
    }

    @Test
    fun stripWebViewMarkerProducesCleanChromeMobileUserAgent() {
        val raw = "Mozilla/5.0 (Linux; Android 16; RMX3800 Build/BP2A; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/136.0.7103.60 Mobile Safari/537.36"
        val cleaned = WeiboSecurity.stripWebViewMarker(raw)
        assertEquals(
            "Mozilla/5.0 (Linux; Android 16; RMX3800 Build/BP2A) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/136.0.7103.60 Mobile Safari/537.36",
            cleaned
        )
    }

    private fun fakeChain(request: Request, onProceed: (Request) -> Unit): Interceptor.Chain =
        object : Interceptor.Chain {
            override fun request(): Request = request
            override fun proceed(request: Request): Response {
                onProceed(request)
                return Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("".toResponseBody())
                    .build()
            }

            override fun connection() = null
            override fun call() = throw UnsupportedOperationException()
            override fun connectTimeoutMillis() = 0
            override fun withConnectTimeout(timeout: Int, unit: java.util.concurrent.TimeUnit) = this
            override fun readTimeoutMillis() = 0
            override fun withReadTimeout(timeout: Int, unit: java.util.concurrent.TimeUnit) = this
            override fun writeTimeoutMillis() = 0
            override fun withWriteTimeout(timeout: Int, unit: java.util.concurrent.TimeUnit) = this
        }
}
