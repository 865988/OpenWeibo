package com.openweibo.app

import android.app.Application
import android.content.Context
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.gif.AnimatedImageDecoder
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import com.openweibo.app.data.FeedCacheStore
import com.openweibo.app.data.ImageSaver
import com.openweibo.app.data.MediaSharer
import com.openweibo.app.data.MutedUsersStore
import com.openweibo.app.data.PostChange
import com.openweibo.app.data.SessionManager
import com.openweibo.app.data.SessionStore
import com.openweibo.app.data.SettingsStore
import com.openweibo.app.data.UpdateChecker
import com.openweibo.app.data.VideoSaver
import com.openweibo.app.data.WeiboApi
import com.openweibo.app.data.WeiboChatApi
import com.openweibo.app.data.WeiboNotificationApi
import com.openweibo.app.data.WeiboParser
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import com.openweibo.app.data.WeiboSecurity
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.serialization.json.Json
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

@androidx.annotation.OptIn(UnstableApi::class)
class AppContainer(context: Context) {
    val appContext = context.applicationContext
    val mobileUserAgent: String = WeiboSecurity.resolveDefaultMobileUserAgent(appContext)
    val sessionManager = SessionManager(SessionStore(appContext))
    val settingsStore = SettingsStore(appContext)
    val postChanges = MutableSharedFlow<PostChange>(extraBufferCapacity = 16)
    val api = WeiboApi(
        contentResolver = appContext.contentResolver,
        desktopCookieProvider = {
            android.webkit.CookieManager.getInstance().getCookie("https://weibo.com/").orEmpty()
        },
        mobileUserAgent = mobileUserAgent,
        onCookiesReceived = { host, setCookies ->
            sessionManager.mergeSetCookies(host, setCookies)
        }
    )
    /** Shared OkHttpClient for Media3 video playback so connections & TLS sessions are reused. */
    val videoHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(false)
        .addNetworkInterceptor(WeiboSecurity.credentialScopingNetworkInterceptor())
        .build()

    /** Shared 150 MB LRU disk cache for instant video seek & replay. */
    val videoCache: SimpleCache by lazy {
        val dir = appContext.cacheDir.resolve("video_cache").apply { mkdirs() }
        SimpleCache(
            dir,
            LeastRecentlyUsedCacheEvictor(150L * 1024L * 1024L),
            StandaloneDatabaseProvider(appContext)
        )
    }

    val imageSaver = ImageSaver(appContext)
    val videoSaver = VideoSaver(appContext)
    val mediaSharer = MediaSharer(appContext)
    val updateChecker = UpdateChecker(appContext)
    val feedCacheStore = FeedCacheStore(appContext)
    val mutedUsersStore = MutedUsersStore(appContext)
    val mutedKeywordsStore = com.openweibo.app.data.MutedKeywordsStore(appContext)
    val draftStore = com.openweibo.app.data.DraftStore(appContext)
    val searchHistoryStore = com.openweibo.app.data.SearchHistoryStore(appContext)
    val historyStore = com.openweibo.app.data.HistoryStore(appContext)
    val refreshSoundPlayer = com.openweibo.app.data.RefreshSoundPlayer(appContext)
    val chatApi = WeiboChatApi(
        contentResolver = appContext.contentResolver,
        json = Json { ignoreUnknownKeys = true; isLenient = true }
    )
    val notificationApi = WeiboNotificationApi(
        json = Json { ignoreUnknownKeys = true; isLenient = true },
        parser = WeiboParser
    )
}

@androidx.annotation.OptIn(UnstableApi::class)
class OpenWeiboApp : Application(), SingletonImageLoader.Factory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        val ua = if (::container.isInitialized) {
            container.mobileUserAgent
        } else {
            WeiboSecurity.resolveDefaultMobileUserAgent(this)
        }
        val imageHttpClient = OkHttpClient.Builder()
            .dispatcher(
                Dispatcher().apply {
                    maxRequests = 80
                    maxRequestsPerHost = 24
                }
            )
            .connectionPool(ConnectionPool(16, 5, TimeUnit.MINUTES))
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .followSslRedirects(false)
            .addInterceptor { chain ->
                val req = chain.request()
                val builder = req.newBuilder()
                if (req.header("Referer") == null && WeiboSecurity.isTrustedWeiboCookieUrl(req.url)) {
                    builder.header("Referer", "https://weibo.com/")
                }
                if (req.header("User-Agent") == null) {
                    builder.header("User-Agent", ua)
                }
                chain.proceed(builder.build())
            }
            .build()

        return ImageLoader.Builder(context)
            .crossfade(false)
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(300L * 1024L * 1024L)
                    .build()
            }
            .components {
                add(AnimatedImageDecoder.Factory())
                add(OkHttpNetworkFetcherFactory(callFactory = { imageHttpClient }))
            }
            .build()
    }
}
