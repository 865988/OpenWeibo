package com.openweibo.app.data

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.TimeUnit

/**
 * Media3 [DataSource] backed by OkHttp that scopes Weibo session cookies strictly to
 * trusted first-party HTTPS domains (including across redirects) and blocks HTTPS->HTTP
 * downgrade redirects.
 */
@UnstableApi
class ScopedCookieHttpDataSource private constructor(
    private val client: OkHttpClient,
    private val userAgent: String,
    private val cookies: String
) : BaseDataSource(/* isNetwork = */ true) {

    class Factory(
        private val userAgent: String,
        private val cookies: String,
        private val client: OkHttpClient = defaultClient()
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource =
            ScopedCookieHttpDataSource(client, userAgent, cookies)
    }

    private var dataSpec: DataSpec? = null
    private var response: Response? = null
    private var inputStream: InputStream? = null
    private var opened = false
    private var bytesToRead = C.LENGTH_UNSET.toLong()
    private var bytesRead = 0L

    override fun open(dataSpec: DataSpec): Long {
        this.dataSpec = dataSpec
        bytesRead = 0L
        bytesToRead = C.LENGTH_UNSET.toLong()
        transferInitializing(dataSpec)

        val url = dataSpec.uri.toString()
        val requestBuilder = Request.Builder()
            .url(url)
            .get()
            .header("User-Agent", userAgent)
            .header("Referer", "https://weibo.com/")
            .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")

        if (dataSpec.position > 0L || dataSpec.length != C.LENGTH_UNSET.toLong()) {
            val end = if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
                dataSpec.position + dataSpec.length - 1L
            } else {
                null
            }
            val range = if (end != null) "bytes=${dataSpec.position}-$end" else "bytes=${dataSpec.position}-"
            requestBuilder.header("Range", range)
        }

        val sanitizedCookies = cookies.replace("\r", "").replace("\n", "").trim()
        if (sanitizedCookies.isNotBlank() && WeiboSecurity.isTrustedWeiboCookieUrl(url)) {
            requestBuilder.header("Cookie", sanitizedCookies)
        }

        val executed = try {
            client.newCall(requestBuilder.build()).execute()
        } catch (e: IOException) {
            throw HttpDataSource.HttpDataSourceException.createForIOException(
                e,
                dataSpec,
                HttpDataSource.HttpDataSourceException.TYPE_OPEN
            )
        }

        response = executed
        val code = executed.code
        if (!executed.isSuccessful) {
            val headers = executed.headers.toMultimap()
            val errorBody = runCatching { executed.body?.bytes() }.getOrNull() ?: ByteArray(0)
            closeQuietly()
            throw HttpDataSource.InvalidResponseCodeException(
                code,
                executed.message,
                null,
                headers,
                dataSpec,
                errorBody
            )
        }

        val body = executed.body ?: run {
            closeQuietly()
            throw HttpDataSource.HttpDataSourceException(
                "Empty response body",
                dataSpec,
                PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
                HttpDataSource.HttpDataSourceException.TYPE_OPEN
            )
        }

        val stream = body.byteStream()
        inputStream = stream

        val contentLength = body.contentLength()
        bytesToRead = when {
            dataSpec.length != C.LENGTH_UNSET.toLong() -> dataSpec.length
            contentLength >= 0L -> contentLength
            else -> C.LENGTH_UNSET.toLong()
        }

        opened = true
        transferStarted(dataSpec)
        return bytesToRead
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        val remaining = if (bytesToRead != C.LENGTH_UNSET.toLong()) {
            val left = bytesToRead - bytesRead
            if (left <= 0L) return C.RESULT_END_OF_INPUT
            minOf(length.toLong(), left).toInt()
        } else {
            length
        }

        val read = try {
            inputStream?.read(buffer, offset, remaining) ?: C.RESULT_END_OF_INPUT
        } catch (e: IOException) {
            val spec = dataSpec ?: throw e
            throw HttpDataSource.HttpDataSourceException.createForIOException(
                e,
                spec,
                HttpDataSource.HttpDataSourceException.TYPE_READ
            )
        }

        if (read == -1) return C.RESULT_END_OF_INPUT
        bytesRead += read
        bytesTransferred(read)
        return read
    }

    override fun getUri(): Uri? =
        response?.request?.url?.toString()?.let(Uri::parse) ?: dataSpec?.uri

    override fun getResponseHeaders(): Map<String, List<String>> =
        response?.headers?.toMultimap() ?: emptyMap()

    override fun close() {
        try {
            closeQuietly()
        } finally {
            if (opened) {
                opened = false
                transferEnded()
            }
            dataSpec = null
        }
    }

    private fun closeQuietly() {
        runCatching { inputStream?.close() }
        inputStream = null
        runCatching { response?.close() }
        response = null
    }

    companion object {
        private val sharedClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .dispatcher(
                    okhttp3.Dispatcher().apply {
                        maxRequests = 32
                        maxRequestsPerHost = 10
                    }
                )
                .connectionPool(okhttp3.ConnectionPool(10, 5, TimeUnit.MINUTES))
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .followRedirects(true)
                .followSslRedirects(false)
                .addNetworkInterceptor(WeiboSecurity.credentialScopingNetworkInterceptor())
                .build()
        }

        fun defaultClient(): OkHttpClient = sharedClient
    }
}
