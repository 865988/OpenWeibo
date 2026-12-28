package com.openweibo.app.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class ImageSaver(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(90, TimeUnit.SECONDS)
        .followSslRedirects(false)
        .build()

    suspend fun saveImages(
        images: List<WeiboImage>,
        postId: String,
        preferOriginal: Boolean = true,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ): SaveResult = withContext(Dispatchers.IO) {
        val uniqueImages = images.distinctBy { if (preferOriginal) it.originalUrl else it.viewerUrl }
        var saved = 0
        var failed = 0
        var firstError: String? = null
        uniqueImages.forEachIndexed { index, image ->
            try {
                saveOne(image, postId, index, preferOriginal)
                saved++
            } catch (error: Exception) {
                failed++
                if (firstError == null) {
                    firstError = error.message ?: "保存失败"
                }
            } finally {
                onProgress(index + 1, uniqueImages.size)
            }
        }
        SaveResult(saved = saved, failed = failed, firstError = firstError)
    }

    private fun saveOne(image: WeiboImage, postId: String, index: Int, preferOriginal: Boolean) {
        val targetUrl = if (preferOriginal) image.originalUrl else image.viewerUrl
        val request = Request.Builder()
            .url(targetUrl)
            .get()
            .header(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 16; Pixel 9) AppleWebKit/537.36 " +
                    "(KHTML, like Gecko) Chrome/136.0.0.0 Mobile Safari/537.36"
            )
            .header("Referer", "https://weibo.com/")
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("下载原图失败 (${response.code})")
            }
            val body = response.body
            val contentType = body.contentType()?.toString()?.lowercase(Locale.US)
            val extension = extensionFor(targetUrl, contentType)
            val mime = mimeFor(extension)
            val fileName = fileName(postId, index, extension)
            saveToMediaStore(fileName, mime, body.byteStream())
        }
    }

    private fun saveToMediaStore(fileName: String, mime: String, input: java.io.InputStream) {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, mime)
            put(
                MediaStore.Images.Media.RELATIVE_PATH,
                "${Environment.DIRECTORY_PICTURES}/OpenWeibo"
            )
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val uri: Uri = resolver.insert(collection, values)
            ?: throw IOException("系统相册无法创建图片")
        try {
            resolver.openOutputStream(uri)?.use { output ->
                input.use { source -> source.copyTo(output) }
            } ?: throw IOException("系统相册无法写入图片")
            val done = ContentValues().apply {
                put(MediaStore.Images.Media.IS_PENDING, 0)
            }
            resolver.update(uri, done, null, null)
        } catch (error: Exception) {
            resolver.delete(uri, null, null)
            throw error
        }
    }

    private fun fileName(postId: String, index: Int, extension: String): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val safePost = postId.filter { it.isLetterOrDigit() }.takeLast(14).ifBlank { "weibo" }
        val millis = System.currentTimeMillis().toString().takeLast(4)
        return "OpenWeibo_${safePost}_${index + 1}_${stamp}_$millis.$extension"
    }

    private fun extensionFor(url: String, contentType: String?): String {
        return when {
            contentType?.contains("png") == true -> "png"
            contentType?.contains("gif") == true -> "gif"
            contentType?.contains("webp") == true -> "webp"
            contentType?.contains("jpeg") == true || contentType?.contains("jpg") == true -> "jpg"
            url.substringBefore('?').endsWith(".png", ignoreCase = true) -> "png"
            url.substringBefore('?').endsWith(".gif", ignoreCase = true) -> "gif"
            url.substringBefore('?').endsWith(".webp", ignoreCase = true) -> "webp"
            else -> "jpg"
        }
    }

    private fun mimeFor(extension: String): String {
        return when (extension) {
            "png" -> "image/png"
            "gif" -> "image/gif"
            "webp" -> "image/webp"
            else -> "image/jpeg"
        }
    }
}
