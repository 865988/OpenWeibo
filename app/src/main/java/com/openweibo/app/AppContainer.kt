package com.openweibo.app

import android.app.Application
import android.content.Context
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.gif.AnimatedImageDecoder
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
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
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {
    val appContext = context.applicationContext
    val sessionManager = SessionManager(SessionStore(appContext))
    val settingsStore = SettingsStore(appContext)
    val postChanges = MutableSharedFlow<PostChange>(extraBufferCapacity = 16)
    val api = WeiboApi(
        contentResolver = appContext.contentResolver,
        desktopCookieProvider = {
            android.webkit.CookieManager.getInstance().getCookie("https://weibo.com/").orEmpty()
        }
    )
    val imageSaver = ImageSaver(appContext)
    val videoSaver = VideoSaver(appContext)
    val mediaSharer = MediaSharer(appContext)
    val updateChecker = UpdateChecker(appContext)
    val feedCacheStore = FeedCacheStore(appContext)
    val mutedUsersStore = MutedUsersStore(appContext)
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

class OpenWeiboApp : Application(), SingletonImageLoader.Factory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        return ImageLoader.Builder(context)
            .components {
                add(AnimatedImageDecoder.Factory())
                add(
                    OkHttpNetworkFetcherFactory(
                        callFactory = {
                            OkHttpClient.Builder()
                                .connectTimeout(20, TimeUnit.SECONDS)
                                .readTimeout(30, TimeUnit.SECONDS)
                                .followSslRedirects(false)
                                .build()
                        }
                    )
                )
            }
            .build()
    }
}
