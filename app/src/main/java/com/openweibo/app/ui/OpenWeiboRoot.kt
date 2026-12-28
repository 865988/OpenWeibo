package com.openweibo.app.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Whatshot
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.SingletonImageLoader
import com.openweibo.app.AppContainer
import com.openweibo.app.data.AppUpdate
import com.openweibo.app.data.AuthenticationException
import com.openweibo.app.data.EditablePost
import com.openweibo.app.data.HotItem
import com.openweibo.app.data.MediaFile
import com.openweibo.app.data.PostChange
import com.openweibo.app.data.SaveResult
import com.openweibo.app.data.Session
import com.openweibo.app.data.ThemeMode
import com.openweibo.app.data.UpdateCheckResult
import com.openweibo.app.data.UpdateChecker
import com.openweibo.app.data.VideoPreview
import com.openweibo.app.data.VideoStream
import com.openweibo.app.data.WeiboImage
import com.openweibo.app.data.WeiboPost
import com.openweibo.app.data.WeiboUser
import com.openweibo.app.ui.account.AccountScreen
import com.openweibo.app.ui.components.AppSnackbar
import com.openweibo.app.ui.components.Avatar
import com.openweibo.app.ui.components.AvatarLaunchOriginStore
import com.openweibo.app.ui.components.Hairline
import com.openweibo.app.ui.components.LocalAvatarLaunchOrigin
import com.openweibo.app.ui.components.LocalRichTextClickHandler
import com.openweibo.app.ui.components.ProfileCircularRevealContainer
import com.openweibo.app.ui.components.RichTextClickHandler
import com.openweibo.app.ui.components.SlideOverOverlayContainer
import androidx.compose.ui.geometry.Rect
import com.openweibo.app.ui.chat.ChatThreadScreen
import com.openweibo.app.ui.chat.ChatThreadViewModel
import com.openweibo.app.ui.message.MessageScreen
import com.openweibo.app.ui.message.MessageViewModel
import com.openweibo.app.ui.compose.ComposeScreen
import com.openweibo.app.ui.compose.ComposeViewModel
import com.openweibo.app.ui.detail.DetailTab
import com.openweibo.app.ui.detail.PostDetailScreen
import com.openweibo.app.ui.detail.PostDetailViewModel
import com.openweibo.app.ui.detail.ShareComposerSheet
import com.openweibo.app.ui.detail.ShareRepostMenuDialog
import com.openweibo.app.ui.feed.DeletePostDialog
import com.openweibo.app.ui.feed.FeedScreen
import com.openweibo.app.ui.feed.FeedViewModel
import com.openweibo.app.ui.feed.LocalLongTextLoader
import com.openweibo.app.ui.feed.LocalPostDetailTopHandler
import com.openweibo.app.ui.feed.LocalPostLikeHandler
import com.openweibo.app.ui.feed.LocalPostOverflowHandler
import com.openweibo.app.ui.feed.LocalPostRepostHandler
import com.openweibo.app.ui.feed.LongTextLoader
import com.openweibo.app.ui.feed.PostManageDialog
import com.openweibo.app.ui.followers.FollowersMode
import com.openweibo.app.ui.followers.FollowersScreen
import com.openweibo.app.ui.followers.FollowersViewModel
import com.openweibo.app.ui.history.HistoryScreen
import com.openweibo.app.ui.hot.HotSearchScreen
import com.openweibo.app.ui.hot.HotSearchViewModel
import com.openweibo.app.ui.login.LoginScreen
import com.openweibo.app.ui.profile.ProfileScreen
import com.openweibo.app.ui.profile.ProfileViewModel
import com.openweibo.app.ui.search.SearchScreen
import com.openweibo.app.ui.search.SearchViewModel
import com.openweibo.app.ui.theme.AppTheme
import com.openweibo.app.ui.theme.OpenWeiboTheme
import com.openweibo.app.ui.theme.monoStyle
import com.openweibo.app.ui.video.VideoPlayerScreen
import com.openweibo.app.ui.viewer.ImageViewer
import com.openweibo.app.ui.viewer.ShareAction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private data class ViewerState(
    val postId: String,
    val images: List<WeiboImage>,
    val index: Int,
    val title: String,
    val originBounds: Map<Int, Rect> = emptyMap()
)

private data class VideoTarget(
    val video: VideoPreview,
    val title: String,
    val cookies: String
)

private data class VideoSaveRequest(
    val stream: VideoStream,
    val title: String,
    val cookies: String
)

private sealed interface OverlayTarget {
    data class Detail(
        val post: WeiboPost,
        val tab: DetailTab,
        val scrollToSection: Boolean = false
    ) : OverlayTarget
    data class Profile(
        val user: WeiboUser,
        val originBounds: Rect? = null
    ) : OverlayTarget
    data class Search(val query: String) : OverlayTarget
    data class Followers(val user: WeiboUser) : OverlayTarget
    data class Following(val user: WeiboUser) : OverlayTarget
    data object History : OverlayTarget
    data object Favorites : OverlayTarget
    data class Compose(val initialMedia: List<MediaFile> = emptyList()) : OverlayTarget
    data class Edit(val post: WeiboPost, val editable: EditablePost) : OverlayTarget
}

private const val UPDATE_CHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L

private data class OverlayEntry(
    val id: Long,
    val target: OverlayTarget,
    val isClosing: Boolean = false
)

private enum class MainTab(val label: String, val icon: ImageVector) {
    Timeline("时间线", Icons.Filled.Timeline),
    Chat("消息", Icons.Filled.Email),
    Hot("热搜", Icons.Filled.LocalFireDepartment),
    Account("我的", Icons.Filled.Person)
}

@Composable
fun OpenWeiboRoot(
    container: AppContainer,
    incomingSharedUris: List<Uri> = emptyList(),
    onSharedUrisConsumed: () -> Unit = {},
    incomingWeiboUrl: String? = null,
    onWeiboUrlConsumed: () -> Unit = {},
    inPipMode: Boolean = false
) {
    val themeMode by container.settingsStore.themeMode.collectAsStateWithLifecycle()
    val themePreset by container.settingsStore.themePreset.collectAsStateWithLifecycle()
    val fontSizeScale by container.settingsStore.fontSizeScale.collectAsStateWithLifecycle()
    val ignoredUpdateVersion by container.settingsStore.ignoredUpdateVersion.collectAsStateWithLifecycle()
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (themeMode) {
        ThemeMode.System -> systemDark
        ThemeMode.Dark -> true
        ThemeMode.Light -> false
    }
    val view = LocalView.current
    SideEffect {
        val window = view.context.findActivity()?.window ?: return@SideEffect
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = !darkTheme
        controller.isAppearanceLightNavigationBars = !darkTheme
    }

    OpenWeiboTheme(
        darkTheme = darkTheme,
        themePreset = themePreset,
        fontSizeScale = fontSizeScale
    ) {
        val colors = AppTheme.colors
        val session by container.sessionManager.session.collectAsStateWithLifecycle()
        val sessionGeneration by container.sessionManager.sessionGeneration.collectAsStateWithLifecycle()
        val snackbarHostState = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()

        var viewer by remember { mutableStateOf<ViewerState?>(null) }
        var videoTarget by remember { mutableStateOf<VideoTarget?>(null) }
        val overlays = remember { mutableStateListOf<OverlayEntry>() }
        var overlaySequence by remember { mutableLongStateOf(0L) }
        var saving by remember { mutableStateOf(false) }
        var saveDone by remember { mutableIntStateOf(0) }
        var saveTotal by remember { mutableIntStateOf(0) }
        var videoSaving by remember { mutableStateOf(false) }
        var videoSaveProgress by remember { mutableFloatStateOf(-1f) }
        var feedRefreshToken by remember { mutableIntStateOf(0) }
        var manageTarget by remember { mutableStateOf<WeiboPost?>(null) }
        var deleteTarget by remember { mutableStateOf<WeiboPost?>(null) }
        var deleting by remember { mutableStateOf(false) }
        var preparingEdit by remember { mutableStateOf(false) }
        var sharing by remember { mutableStateOf(false) }
        var pendingMessageUser by remember { mutableStateOf<WeiboUser?>(null) }
        var pendingMainTab by remember { mutableStateOf<MainTab?>(null) }
        var overflowTarget by remember { mutableStateOf<WeiboPost?>(null) }
        var freeSelectTextTarget by remember { mutableStateOf<String?>(null) }
        var repostMenuTarget by remember { mutableStateOf<WeiboPost?>(null) }
        var repostSheetTarget by remember { mutableStateOf<WeiboPost?>(null) }
        var outerRepostDraft by rememberSaveable { mutableStateOf("") }
        var outerRepostAlsoComment by rememberSaveable { mutableStateOf(false) }
        var outerRepostSubmitting by remember { mutableStateOf(false) }
        var availableUpdate by remember { mutableStateOf<AppUpdate?>(null) }
        var showUpdateDialog by remember { mutableStateOf(false) }
        var checkingUpdate by remember { mutableStateOf(false) }
        var lastUpdateCheckAt by remember { mutableLongStateOf(0L) }
        var cacheSizeLabel by remember { mutableStateOf("计算中") }
        val currentVersion = remember { container.updateChecker.currentVersionName() }
        val mutedUids by container.mutedUsersStore.mutedUids.collectAsStateWithLifecycle()
        val mutedKeywords by container.mutedKeywordsStore.keywords.collectAsStateWithLifecycle()
        val historyPosts by container.historyStore.items.collectAsStateWithLifecycle()
        val visibleUpdateVersion = availableUpdate?.latestVersion?.takeIf {
            it.isNotBlank() && it != ignoredUpdateVersion
        }

        fun notify(message: String, long: Boolean = false) {
            if (message.isBlank()) return
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(
                    message = message,
                    duration = if (long) SnackbarDuration.Long else SnackbarDuration.Short
                )
            }
        }

        fun refreshCacheSize() {
            scope.launch {
                val bytes = withContext(Dispatchers.IO) {
                    dirSizeBytes(container.appContext.cacheDir)
                }
                cacheSizeLabel = formatCacheSize(bytes)
            }
        }

        fun clearAppCache() {
            scope.launch {
                withContext(Dispatchers.IO) {
                    var coilCacheDir: File? = null
                    runCatching {
                        val loader = SingletonImageLoader.get(container.appContext)
                        loader.memoryCache?.clear()
                        coilCacheDir = loader.diskCache?.directory?.toFile()
                        loader.diskCache?.clear()
                    }
                    runCatching {
                        val skipName = coilCacheDir?.name ?: "image_cache"
                        container.appContext.cacheDir.listFiles()?.forEach { child ->
                            if (child.name != skipName && child.name != "video_cache") {
                                child.deleteRecursively()
                            }
                        }
                    }
                }
                refreshCacheSize()
                notify("已清理图片与数据缓存")
            }
        }

        fun checkForUpdates(manual: Boolean) {
            if (manual && availableUpdate != null) {
                showUpdateDialog = true
                return
            }
            if (checkingUpdate) return
            checkingUpdate = true
            lastUpdateCheckAt = SystemClock.elapsedRealtime()
            scope.launch {
                try {
                    when (val result = container.updateChecker.checkForUpdate()) {
                        is UpdateCheckResult.Available -> {
                            availableUpdate = result.update
                            if (manual) showUpdateDialog = true
                        }
                        is UpdateCheckResult.UpToDate -> {
                            availableUpdate = null
                            if (manual) notify("当前已是最新版本 v${result.currentVersion}")
                        }
                        is UpdateCheckResult.Failed -> {
                            if (manual) notify(result.message)
                        }
                    }
                } finally {
                    checkingUpdate = false
                }
            }
        }

        LaunchedEffect(Unit) {
            checkForUpdates(manual = false)
            refreshCacheSize()
            com.openweibo.app.data.WeiboEmojiRegistry.ensureRemoteCatalogLoaded()
        }

        val lifecycleOwner = LocalLifecycleOwner.current
        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    val elapsed = SystemClock.elapsedRealtime() - lastUpdateCheckAt
                    if (lastUpdateCheckAt > 0L && elapsed >= UPDATE_CHECK_INTERVAL_MS) {
                        checkForUpdates(manual = false)
                    }
                    refreshCacheSize()
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }

        fun closeOverlays() {
            viewer = null
            videoTarget = null
            overlays.clear()
            manageTarget = null
            deleteTarget = null
        }

        var verifyingLoginExpiry by remember { mutableStateOf(false) }

        fun handleLoginExpired(reason: String = "登录已过期，请重新登录") {
            val activeSession = container.sessionManager.current ?: return
            if (verifyingLoginExpiry) return
            verifyingLoginExpiry = true
            scope.launch {
                try {
                    val alive = container.api.isSessionAlive(activeSession)
                    if (!alive && container.sessionManager.current?.uid == activeSession.uid) {
                        closeOverlays()
                        container.feedCacheStore.clearAll()
                        container.sessionManager.clear()
                        notify(reason, long = true)
                    } else if (alive) {
                        notify("微博接口临时风控波动，请稍后重试")
                    }
                } finally {
                    verifyingLoginExpiry = false
                }
            }
        }

        fun pushOverlay(target: OverlayTarget) {
            overlaySequence += 1L
            overlays.add(OverlayEntry(overlaySequence, target))
        }

        LaunchedEffect(incomingSharedUris, session?.uid) {
            if (incomingSharedUris.isEmpty() || session == null) return@LaunchedEffect
            val media = withContext(Dispatchers.IO) {
                resolveSharedMedia(container.appContext, incomingSharedUris)
            }
            onSharedUrisConsumed()
            if (media.isNotEmpty()) {
                pushOverlay(OverlayTarget.Compose(initialMedia = media))
            } else {
                notify("无法读取分享的媒体文件")
            }
        }

        val avatarOriginStore = remember { AvatarLaunchOriginStore() }
        val imageOriginStore = remember { com.openweibo.app.ui.components.ImageLaunchOriginStore() }

        fun removeOverlay(entryId: Long) {
            val index = overlays.indexOfLast { it.id == entryId }
            if (index >= 0) overlays.removeAt(index)
        }

        fun popOverlay(entryId: Long) {
            val index = overlays.indexOfLast { it.id == entryId }
            if (index < 0) return
            val entry = overlays[index]
            if (entry.target is OverlayTarget.Detail || entry.target is OverlayTarget.Profile) {
                if (!entry.isClosing) {
                    overlays[index] = entry.copy(isClosing = true)
                }
            } else {
                overlays.removeAt(index)
            }
        }

        fun startSave(postId: String, images: List<WeiboImage>, preferOriginal: Boolean = true) {
            if (images.isEmpty()) return
            if (saving) {
                notify("正在保存上一批图片，请稍候")
                return
            }
            saving = true
            saveDone = 0
            saveTotal = images.distinctBy { if (preferOriginal) it.originalUrl else it.viewerUrl }.size
            scope.launch {
                val result = try {
                    container.imageSaver.saveImages(
                        images = images,
                        postId = postId,
                        preferOriginal = preferOriginal
                    ) { done, total ->
                        saveDone = done
                        saveTotal = total
                    }
                } catch (error: Exception) {
                    SaveResult(
                        saved = 0,
                        failed = saveTotal,
                        firstError = error.message ?: "保存失败"
                    )
                }
                saving = false
                saveDone = 0
                saveTotal = 0
                notify(saveMessage(result), long = result.failed > 0)
            }
        }

        fun startVideoSave(request: VideoSaveRequest) {
            if (videoSaving) {
                notify("正在下载视频，请稍候")
                return
            }
            videoSaving = true
            videoSaveProgress = -1f
            scope.launch {
                try {
                    val fileName = container.videoSaver.saveVideo(
                        stream = request.stream,
                        title = request.title,
                        cookies = request.cookies
                    ) { downloaded, total ->
                        videoSaveProgress = if (total > 0L) {
                            (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                        } else {
                            -1f
                        }
                    }
                    notify("视频已保存到 Movies/OpenWeibo：$fileName", long = true)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    notify("视频保存失败：${error.message ?: "请重试"}", long = true)
                } finally {
                    videoSaving = false
                    videoSaveProgress = -1f
                }
            }
        }

        fun performSave(postId: String, images: List<WeiboImage>) {
            if (images.isEmpty()) return
            startSave(postId, images, preferOriginal = true)
        }

        fun performSaveWithQuality(
            postId: String,
            images: List<WeiboImage>,
            preferOriginal: Boolean
        ) {
            if (images.isEmpty()) return
            startSave(postId, images, preferOriginal = preferOriginal)
        }

        fun performVideoSave(title: String, cookies: String, stream: VideoStream) {
            if (stream.isHls) {
                notify("HLS 流暂不支持直接下载，请切换到 MP4 清晰度")
                return
            }
            if (videoSaving) {
                notify("正在下载视频，请稍候")
                return
            }
            startVideoSave(VideoSaveRequest(stream = stream, title = title, cookies = cookies))
        }

        fun openViewer(
            postId: String,
            images: List<WeiboImage>,
            index: Int,
            title: String
        ) {
            if (images.isEmpty()) return
            viewer = ViewerState(
                postId = postId,
                images = images,
                index = index.coerceIn(0, images.lastIndex),
                title = title,
                originBounds = imageOriginStore.consume()
            )
        }

        fun performEditImage(image: WeiboImage) {
            if (sharing) {
                notify("正在准备图片，请稍候")
                return
            }
            sharing = true
            scope.launch {
                try {
                    val extension = if (image.isGif) "gif" else "jpg"
                    val fileName = "OpenWeibo_edit_${System.currentTimeMillis()}.$extension"
                    val file = container.mediaSharer.downloadForShare(image.originalUrl, fileName)
                    val ok = container.mediaSharer.editImage(file)
                    if (!ok) {
                        notify("未检测到可用的图片编辑应用")
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    notify("打开编辑失败：${error.message ?: "请重试"}", long = true)
                } finally {
                    sharing = false
                }
            }
        }

        fun performShare(image: WeiboImage, action: ShareAction) {
            if (sharing) {
                notify("正在准备分享内容，请稍候")
                return
            }
            sharing = true
            scope.launch {
                try {
                    val extension = if (image.isGif) "gif" else "jpg"
                    val fileName = "OpenWeibo_share_${System.currentTimeMillis()}.$extension"
                    val file = container.mediaSharer.downloadForShare(image.originalUrl, fileName)
                    val caption = "来自 OpenWeibo 分享"
                    when (action) {
                        ShareAction.System -> {
                            container.mediaSharer.shareToSystem(file, caption)
                        }

                        is ShareAction.ToTarget -> {
                            val ok = container.mediaSharer.shareTo(action.target, file, caption)
                            if (!ok) {
                                notify("未检测到${action.target.label}，可改用「分享图片」")
                            }
                        }
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    notify("分享失败：${error.message ?: "请重试"}", long = true)
                } finally {
                    sharing = false
                }
            }
        }

        fun openVideo(video: VideoPreview, title: String) {
            videoTarget = VideoTarget(
                video = video,
                title = title,
                cookies = session?.cookies.orEmpty()
            )
        }

        fun openPost(
            post: WeiboPost,
            tab: DetailTab = DetailTab.Comments,
            scrollToSection: Boolean = false
        ) {
            if (post.id.isBlank() && post.bid.isBlank()) {
                notify("这条微博暂时无法打开")
                return
            }
            container.historyStore.record(post)
            pushOverlay(OverlayTarget.Detail(post, tab, scrollToSection))
        }

        fun openProfile(user: WeiboUser) {
            if (user.id.isBlank()) {
                notify("无法打开该用户主页")
                return
            }
            val top = overlays.lastOrNull { !it.isClosing }?.target
            if (top is OverlayTarget.Profile && top.user.id == user.id) return
            val originBounds = avatarOriginStore.consumeFor(user.id)?.boundsInRoot
            pushOverlay(OverlayTarget.Profile(user, originBounds))
        }

        /**
         * Notification rows only carry a uid, so resolve a minimal profile first;
         * the profile screen reloads the full user info on its own.
         */
        fun openUserByUid(uid: String) {
            if (uid.isBlank()) {
                notify("无法打开该用户主页")
                return
            }
            val activeSession = session ?: return
            scope.launch {
                try {
                    val user = container.api.fetchUser(activeSession, uid)
                    if (user == null) {
                        notify("无法打开该用户主页")
                    } else {
                        openProfile(user)
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    notify(error.message ?: "无法打开该用户主页")
                }
            }
        }

        fun requestEdit(post: WeiboPost) {
            manageTarget = null
            if (preparingEdit) {
                notify("正在读取上一条微博的编辑内容，请稍候")
                return
            }
            if (post.video != null || post.retweet != null) {
                notify("含视频或转发的微博暂不支持编辑")
                return
            }
            if (post.id.isBlank()) {
                notify("这条微博暂时无法编辑")
                return
            }
            val activeSession = session ?: return
            preparingEdit = true
            notify("正在读取编辑内容…")
            scope.launch {
                try {
                    val editable = container.api.loadEditablePost(activeSession, post.id)
                    val sourcePicIds = post.images
                        .map { it.pid.trim() }
                        .filter { it.isNotEmpty() }
                    val picIds = editable.picIds.ifEmpty { sourcePicIds }
                    if (post.images.isNotEmpty() && picIds.isEmpty()) {
                        notify("无法读取原图信息，这条微博暂不支持编辑", long = true)
                        return@launch
                    }
                    pushOverlay(
                        OverlayTarget.Edit(post, editable.copy(picIds = picIds))
                    )
                } catch (error: CancellationException) {
                    throw error
                } catch (error: AuthenticationException) {
                    manageTarget = null
                    deleteTarget = null
                    handleLoginExpired(error.message ?: "登录状态已过期，请重新登录")
                } catch (error: Exception) {
                    notify(error.message ?: "无法编辑这条微博", long = true)
                } finally {
                    preparingEdit = false
                }
            }
        }

        fun requestDelete(post: WeiboPost) {
            manageTarget = null
            if (deleting) return
            deleteTarget = post
        }

        fun performDelete() {
            val target = deleteTarget ?: return
            if (deleting) return
            val activeSession = session ?: return
            deleting = true
            scope.launch {
                try {
                    container.api.deleteStatus(activeSession, target.id)
                    container.postChanges.emit(PostChange.Deleted(target.id))
                    overlays.removeAll { entry ->
                        val detail = entry.target as? OverlayTarget.Detail
                        detail?.post?.id == target.id
                    }
                    deleteTarget = null
                    notify("微博已删除", long = true)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: AuthenticationException) {
                    deleteTarget = null
                    handleLoginExpired(error.message ?: "登录状态已过期，请重新登录")
                } catch (error: Exception) {
                    deleteTarget = null
                    notify("删除失败：${error.message ?: "请重试"}", long = true)
                } finally {
                    deleting = false
                }
            }
        }

        fun applyEdit(source: WeiboPost, content: String) {
            val text = content.trim().ifBlank {
                if (source.images.isNotEmpty()) "分享图片" else "分享微博"
            }
            val updated = source.copy(text = text, isLongText = false)
            overlays.indices.forEach { index ->
                val target = overlays[index].target
                if (target is OverlayTarget.Detail && target.post.id == source.id) {
                    overlays[index] = overlays[index].copy(
                        target = target.copy(post = updated)
                    )
                }
            }
            scope.launch {
                container.postChanges.emit(PostChange.Edited(updated))
            }
            notify("微博已更新", long = true)
        }

        LaunchedEffect(incomingWeiboUrl, session?.uid) {
            val rawUrl = incomingWeiboUrl?.trim().orEmpty()
            val activeSession = session
            if (rawUrl.isBlank() || activeSession == null) return@LaunchedEffect
            onWeiboUrlConsumed()
            val parsedUri = runCatching { Uri.parse(rawUrl) }.getOrNull() ?: return@LaunchedEffect
            val segments = parsedUri.pathSegments.orEmpty()
            val first = segments.getOrNull(0).orEmpty().lowercase()
            val second = segments.getOrNull(1).orEmpty()
            when {
                (first == "detail" || first == "status") && second.isNotBlank() -> {
                    notify("正在打开微博…")
                    runCatching { container.api.fetchPost(activeSession, second) }
                        .onSuccess { post ->
                            if (post != null) {
                                openPost(post, DetailTab.Comments, scrollToSection = false)
                            } else {
                                notify("未找到对应微博")
                            }
                        }
                        .onFailure { notify(it.message ?: "无法加载该微博") }
                }
                (first == "u" || first == "profile") && second.isNotBlank() -> {
                    openUserByUid(second)
                }
                first == "n" && second.isNotBlank() -> {
                    val decoded = Uri.decode(second)
                    runCatching { container.api.searchUsers(activeSession, decoded) }
                        .onSuccess { users ->
                            val match = users.firstOrNull {
                                it.screenName.equals(decoded, ignoreCase = true)
                            } ?: users.firstOrNull()
                            if (match != null) openProfile(match) else notify("未找到用户 @$decoded")
                        }
                        .onFailure { notify("无法打开用户主页") }
                }
            }
        }

        LaunchedEffect(Unit) {
            container.postChanges.collect { change ->
                when (change) {
                    is PostChange.LikeToggled -> {
                        overlays.indices.forEach { index ->
                            val target = overlays[index].target
                            if (target is OverlayTarget.Detail && target.post.id == change.postId) {
                                overlays[index] = overlays[index].copy(
                                    target = target.copy(
                                        post = target.post.copy(
                                            liked = change.liked,
                                            likesCount = change.likesCount
                                        )
                                    )
                                )
                            }
                        }
                    }
                    is PostChange.FavoriteToggled -> {
                        overlays.indices.forEach { index ->
                            val target = overlays[index].target
                            if (target is OverlayTarget.Detail && target.post.id == change.postId) {
                                overlays[index] = overlays[index].copy(
                                    target = target.copy(
                                        post = target.post.copy(favorited = change.favorited)
                                    )
                                )
                            }
                        }
                    }
                    else -> Unit
                }
            }
        }

        val loggedIn = session != null
        val paletteOverlayOpen = overlays.any { !it.isClosing }
        val topOverlay = overlays.lastOrNull { !it.isClosing }?.target
        val snackbarBottom = when {
            viewer != null || videoTarget != null -> 6.dp
            topOverlay is OverlayTarget.Detail -> 76.dp
            loggedIn && !paletteOverlayOpen -> 62.dp
            else -> 6.dp
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.bg)
        ) {
            val currentSession = session
            if (currentSession == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                ) {
                    LoginScreen(
                        container = container,
                        onAuthenticated = { authenticated ->
                            closeOverlays()
                            container.sessionManager.set(authenticated)
                            notify("已登录：${authenticated.screenName}")
                        },
                        onSnackbar = { notify(it) }
                    )
                }
            } else {
                CompositionLocalProvider(
                    LocalAvatarLaunchOrigin provides avatarOriginStore,
                    com.openweibo.app.ui.components.LocalImageLaunchOrigin provides imageOriginStore,
                    LocalLongTextLoader provides LongTextLoader { statusId ->
                        val activeSession = container.sessionManager.current
                            ?: throw AuthenticationException("登录状态已过期，请重新登录")
                        container.api.fetchLongText(activeSession, statusId)
                    },
                    LocalPostOverflowHandler provides { post ->
                        overflowTarget = post
                    },
                    LocalPostDetailTopHandler provides { post ->
                        openPost(post, DetailTab.Comments, scrollToSection = false)
                    },
                    LocalPostRepostHandler provides { post ->
                        repostMenuTarget = post
                    },
                    LocalPostLikeHandler provides { post, like ->
                        val activeSession = container.sessionManager.current
                        if (activeSession != null && post.id.isNotBlank()) {
                            val previousLiked = post.liked
                            val previousCount = post.likesCount
                            val nextCount = (previousCount + if (like) 1 else -1).coerceAtLeast(0)
                            container.postChanges.tryEmit(
                                PostChange.LikeToggled(post.id, like, nextCount)
                            )
                            scope.launch {
                                runCatching {
                                    container.api.setPostLike(activeSession, post.id, like)
                                }.onFailure { error ->
                                    container.postChanges.tryEmit(
                                        PostChange.LikeToggled(post.id, previousLiked, previousCount)
                                    )
                                    if (error is AuthenticationException) {
                                        handleLoginExpired()
                                    } else {
                                        notify(error.message ?: if (like) "点赞失败" else "取消点赞失败")
                                    }
                                }
                            }
                        }
                    },
                    com.openweibo.app.ui.detail.LocalMentionUserSource provides object : com.openweibo.app.ui.detail.MentionUserSource {
                        override suspend fun loadFollowing(page: Int) =
                            container.api.fetchFollowing(currentSession, currentSession.uid, page)

                        override suspend fun searchUsers(query: String) =
                            container.api.searchUsers(currentSession, query)
                    },
                    com.openweibo.app.ui.components.LocalRefreshSound provides {
                        if (container.settingsStore.refreshSoundEnabled.value) {
                            container.refreshSoundPlayer.play(container.settingsStore.refreshSoundStyle.value)
                        }
                    },
                    LocalRichTextClickHandler provides object : RichTextClickHandler {
                        override fun onTopicClick(topic: String) {
                            if (topic.isNotBlank()) {
                                pushOverlay(OverlayTarget.Search(topic))
                            }
                        }

                        override fun onMentionClick(screenName: String) {
                            val name = screenName.trim()
                            if (name.isEmpty()) return
                            val activeSession = container.sessionManager.current ?: return
                            scope.launch {
                                val matched = runCatching {
                                    container.api.searchUsers(activeSession, name)
                                }.getOrNull()?.let { list ->
                                    list.firstOrNull { it.screenName.equals(name, ignoreCase = true) }
                                        ?: list.firstOrNull()
                                }
                                if (matched != null) {
                                    openProfile(matched)
                                } else {
                                    pushOverlay(OverlayTarget.Search(name))
                                }
                            }
                        }

                        private fun openInlineImage(imageUrl: String) {
                            openViewer(
                                postId = "inline-${imageUrl.hashCode()}",
                                images = listOf(
                                    WeiboImage(
                                        thumbnailUrl = imageUrl,
                                        originalUrl = imageUrl
                                    )
                                ),
                                index = 0,
                                title = "查看图片"
                            )
                        }

                        override fun onUrlClick(url: String) {
                            val normalized = when {
                                url.startsWith("https://") -> url
                                url.startsWith("http://") -> "https://" + url.removePrefix("http://")
                                else -> return
                            }
                            if (com.openweibo.app.data.WeiboText.isLikelyImageUrl(normalized)) {
                                openInlineImage(normalized)
                                return
                            }
                            runCatching {
                                container.appContext.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(normalized))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }.onFailure {
                                notify("无法打开链接")
                            }
                        }

                        override fun onImageUrlClick(url: String) {
                            val normalized = when {
                                url.startsWith("https://") -> url
                                url.startsWith("http://") -> "https://" + url.removePrefix("http://")
                                else -> return
                            }
                            if (com.openweibo.app.data.WeiboText.isLikelyImageUrl(normalized)) {
                                openInlineImage(normalized)
                                return
                            }
                            scope.launch {
                                val resolved = container.api.resolveRedirectUrl(normalized)
                                if (com.openweibo.app.data.WeiboText.isLikelyImageUrl(resolved)) {
                                    openInlineImage(resolved)
                                } else {
                                    onUrlClick(resolved)
                                }
                            }
                        }
                    }
                ) {
                val sessionKey = "${currentSession.uid}-$sessionGeneration"
                MainScaffold(
                    container = container,
                    session = currentSession,
                    themeMode = themeMode,
                    onThemeModeChange = { container.settingsStore.setThemeMode(it) },
                    overlayOpen = paletteOverlayOpen,
                    viewerOpen = viewer != null || videoTarget != null,
                    onOpenImages = ::openViewer,
                    onSaveImages = ::performSave,
                    onOpenComments = { post -> openPost(post, DetailTab.Comments, scrollToSection = true) },
                    onOpenReposts = { post -> openPost(post, DetailTab.Reposts, scrollToSection = true) },
                    onOpenVideo = ::openVideo,
                    onOpenUser = ::openProfile,
                    onOpenHotItem = { item ->
                        pushOverlay(OverlayTarget.Search(item.title))
                    },
                    onOpenFollowers = { pushOverlay(OverlayTarget.Followers(currentSession.toWeiboUser())) },
                    onOpenFollowing = { pushOverlay(OverlayTarget.Following(currentSession.toWeiboUser())) },
                    onOpenHistory = { pushOverlay(OverlayTarget.History) },
                    feedRefreshToken = feedRefreshToken,
                    onCompose = { pushOverlay(OverlayTarget.Compose()) },
                    onOpenSearch = { pushOverlay(OverlayTarget.Search("")) },
                    onManagePost = { manageTarget = it },
                    onSnackbar = { notify(it) },
                    onLoginExpired = {
                        handleLoginExpired()
                    },
                    onLogout = {
                        closeOverlays()
                        container.feedCacheStore.clearAll()
                        container.sessionManager.clear()
                        notify("已退出登录，本机会话已清除")
                    },
                    pendingMessageTarget = pendingMessageUser,
                    onPendingMessageConsumed = { pendingMessageUser = null },
                    pendingMainTab = pendingMainTab,
                    onPendingMainTabConsumed = { pendingMainTab = null },
                    darkTheme = darkTheme,
                    onOpenUserByUid = ::openUserByUid,
                    currentVersion = currentVersion,
                    latestVersion = visibleUpdateVersion,
                    checkingUpdate = checkingUpdate,
                    onCheckUpdate = { checkForUpdates(manual = true) },
                    mutedCount = mutedUids.size,
                    onClearMuted = {
                        container.mutedUsersStore.clearAll()
                        feedRefreshToken += 1
                        notify("已解除全部屏蔽，正在刷新时间线")
                    },
                    mutedKeywords = mutedKeywords,
                    onAddMutedKeyword = { kw ->
                        if (container.mutedKeywordsStore.add(kw)) {
                            notify("已屏蔽关键词「$kw」")
                        }
                    },
                    onRemoveMutedKeyword = { kw ->
                        container.mutedKeywordsStore.remove(kw)
                        feedRefreshToken += 1
                        notify("已移除屏蔽词「$kw」")
                    },
                    onClearMutedKeywords = {
                        container.mutedKeywordsStore.clearAll()
                        feedRefreshToken += 1
                        notify("已清空全部屏蔽词")
                    },
                    onOpenFavorites = { pushOverlay(OverlayTarget.Favorites) },
                    cacheSizeLabel = cacheSizeLabel,
                    onClearCache = ::clearAppCache
                )

                overlays.forEach { entry ->
                    key(entry.id) {
                        when (val target = entry.target) {
                            is OverlayTarget.Search -> {
                                val searchViewModel: SearchViewModel = viewModel(
                                    key = "search-$sessionKey-${target.query}",
                                    factory = SearchViewModel.factory(container, target.query)
                                )
                                SearchScreen(
                                    query = target.query,
                                    viewModel = searchViewModel,
                                    onClose = { popOverlay(entry.id) },
                                    onOpenHotTab = {
                                        closeOverlays()
                                        pendingMainTab = MainTab.Hot
                                    },
                                    onOpenImages = ::openViewer,
                                    onSaveImages = ::performSave,
                                    onOpenComments = { post ->
                                        openPost(post, DetailTab.Comments, scrollToSection = true)
                                    },
                                    onOpenReposts = { post ->
                                        openPost(post, DetailTab.Reposts, scrollToSection = true)
                                    },
                                    onOpenVideo = ::openVideo,
                                    onOpenUser = ::openProfile,
                                    currentUid = currentSession.uid,
                                    onManagePost = { manageTarget = it },
                                    onSnackbar = { notify(it) },
                                    onLoginExpired = {
                                        handleLoginExpired()
                                    }
                                )
                            }

                            is OverlayTarget.Favorites -> {
                                val favoritesViewModel: com.openweibo.app.ui.favorites.FavoritesViewModel = viewModel(
                                    key = "favorites-$sessionKey",
                                    factory = com.openweibo.app.ui.favorites.FavoritesViewModel.factory(container)
                                )
                                com.openweibo.app.ui.favorites.FavoritesScreen(
                                    viewModel = favoritesViewModel,
                                    currentUid = currentSession.uid,
                                    onClose = { popOverlay(entry.id) },
                                    onOpenImages = ::openViewer,
                                    onSaveImages = ::performSave,
                                    onOpenComments = { post ->
                                        openPost(post, DetailTab.Comments, scrollToSection = true)
                                    },
                                    onOpenReposts = { post ->
                                        openPost(post, DetailTab.Reposts, scrollToSection = true)
                                    },
                                    onOpenVideo = ::openVideo,
                                    onOpenUser = ::openProfile,
                                    onOpenOriginal = { post ->
                                        openPost(post, DetailTab.Comments, scrollToSection = false)
                                    },
                                    onManagePost = { manageTarget = it },
                                    onSnackbar = { notify(it) },
                                    onLoginExpired = {
                                        handleLoginExpired()
                                    }
                                )
                            }

                            is OverlayTarget.Detail -> {
                                val detailViewModel: PostDetailViewModel = viewModel(
                                    key = "detail-$sessionKey-${target.post.id}",
                                    factory = PostDetailViewModel.factory(
                                        container = container,
                                        statusId = target.post.id,
                                        initialLiked = target.post.liked,
                                        initialLikesCount = target.post.likesCount
                                    )
                                )
                                SlideOverOverlayContainer(
                                    isClosing = entry.isClosing,
                                    onDismissed = { removeOverlay(entry.id) }
                                ) {
                                    PostDetailScreen(
                                        post = target.post,
                                        viewModel = detailViewModel,
                                        initialTab = target.tab,
                                        scrollToSection = target.scrollToSection,
                                        onClose = { popOverlay(entry.id) },
                                        onOpenImages = ::openViewer,
                                        onSaveImages = ::performSave,
                                        onOpenVideo = ::openVideo,
                                        onOpenUser = ::openProfile,
                                        onOpenPost = { post ->
                                            openPost(post, DetailTab.Comments, scrollToSection = false)
                                        },
                                        currentUid = currentSession.uid,
                                        onManagePost = { manageTarget = it },
                                        onSnackbar = { notify(it) },
                                        onLoginExpired = {
                                            handleLoginExpired()
                                        }
                                    )
                                }
                            }

                            is OverlayTarget.Profile -> {
                                val profileViewModel: ProfileViewModel = viewModel(
                                    key = "profile-$sessionKey-${target.user.id}",
                                    factory = ProfileViewModel.factory(
                                        container,
                                        target.user.id,
                                        target.user
                                    )
                                )
                                var targetAvatarBounds by remember(entry.id) { mutableStateOf<Rect?>(null) }
                                ProfileCircularRevealContainer(
                                    user = target.user,
                                    originBounds = target.originBounds,
                                    targetAvatarBounds = targetAvatarBounds,
                                    isClosing = entry.isClosing,
                                    onDismissed = { removeOverlay(entry.id) }
                                ) { hideHeaderAvatar ->
                                    ProfileScreen(
                                        initialUser = target.user,
                                        viewModel = profileViewModel,
                                        onClose = { popOverlay(entry.id) },
                                        onOpenImages = ::openViewer,
                                        onSaveImages = ::performSave,
                                        onOpenComments = { post ->
                                            openPost(post, DetailTab.Comments, scrollToSection = true)
                                        },
                                        onOpenReposts = { post ->
                                            openPost(post, DetailTab.Reposts, scrollToSection = true)
                                        },
                                        onOpenVideo = ::openVideo,
                                        onOpenUser = ::openProfile,
                                        currentUid = currentSession.uid,
                                        onManagePost = { manageTarget = it },
                                        onSendMessage = { user ->
                                            closeOverlays()
                                            pendingMessageUser = user
                                        },
                                        onOpenFollowers = { user ->
                                            pushOverlay(OverlayTarget.Followers(user))
                                        },
                                        onOpenFollowing = { user ->
                                            pushOverlay(OverlayTarget.Following(user))
                                        },
                                        onSnackbar = { notify(it) },
                                        onLoginExpired = {
                                            handleLoginExpired()
                                        },
                                        hideHeaderAvatar = hideHeaderAvatar,
                                        onAvatarBoundsChanged = { targetAvatarBounds = it }
                                    )
                                }
                            }

                            is OverlayTarget.Followers -> {
                                val targetUser = target.user
                                val isSelf = targetUser.id.trim() == currentSession.uid.trim()
                                val followersViewModel: FollowersViewModel = viewModel(
                                    key = "followers-$sessionKey-${targetUser.id}",
                                    factory = FollowersViewModel.factory(
                                        container,
                                        targetUser.id
                                    )
                                )
                                FollowersScreen(
                                    session = currentSession,
                                    viewModel = followersViewModel,
                                    onClose = { popOverlay(entry.id) },
                                    onOpenUser = ::openProfile,
                                    onLoginExpired = {
                                        handleLoginExpired()
                                    },
                                    targetName = targetUser.screenName,
                                    isSelf = isSelf
                                )
                            }

                            is OverlayTarget.Following -> {
                                val targetUser = target.user
                                val isSelf = targetUser.id.trim() == currentSession.uid.trim()
                                val followingViewModel: FollowersViewModel = viewModel(
                                    key = "following-$sessionKey-${targetUser.id}",
                                    factory = FollowersViewModel.factory(
                                        container,
                                        targetUser.id,
                                        FollowersMode.Following
                                    )
                                )
                                FollowersScreen(
                                    session = currentSession,
                                    viewModel = followingViewModel,
                                    onClose = { popOverlay(entry.id) },
                                    onOpenUser = ::openProfile,
                                    onLoginExpired = {
                                        handleLoginExpired()
                                    },
                                    mode = FollowersMode.Following,
                                    targetName = targetUser.screenName,
                                    isSelf = isSelf
                                )
                            }

                            OverlayTarget.History -> {
                                HistoryScreen(
                                    posts = historyPosts,
                                    onClose = { popOverlay(entry.id) },
                                    onClear = {
                                        container.historyStore.clear()
                                        notify("已清空浏览历史")
                                    },
                                    onOpenImages = ::openViewer,
                                    onSaveImages = ::performSave,
                                    onOpenComments = { post ->
                                        openPost(post, DetailTab.Comments, scrollToSection = true)
                                    },
                                    onOpenReposts = { post ->
                                        openPost(post, DetailTab.Reposts, scrollToSection = true)
                                    },
                                    onOpenVideo = ::openVideo,
                                    onOpenUser = ::openProfile,
                                    currentUid = currentSession.uid,
                                    onManagePost = { manageTarget = it },
                                    onSnackbar = { notify(it) }
                                )
                            }

                            is OverlayTarget.Compose -> {
                                val composeViewModel: ComposeViewModel = viewModel(
                                    key = "compose-$sessionKey-${entry.id}",
                                    factory = ComposeViewModel.factory(
                                        container = container,
                                        initialMedia = target.initialMedia
                                    )
                                )
                                ComposeScreen(
                                    viewModel = composeViewModel,
                                    session = currentSession,
                                    onClose = { popOverlay(entry.id) },
                                    onPublished = {
                                        popOverlay(entry.id)
                                        feedRefreshToken += 1
                                        notify("发布成功，正在刷新时间线", long = true)
                                    },
                                    onLoginExpired = {
                                        handleLoginExpired()
                                    }
                                )
                            }

                            is OverlayTarget.Edit -> {
                                val composeViewModel: ComposeViewModel = viewModel(
                                    key = "edit-$sessionKey-${entry.id}",
                                    factory = ComposeViewModel.factory(container, target.editable)
                                )
                                ComposeScreen(
                                    viewModel = composeViewModel,
                                    session = currentSession,
                                    onClose = { popOverlay(entry.id) },
                                    onPublished = {},
                                    onLoginExpired = {
                                        handleLoginExpired()
                                    },
                                    onEdited = { content ->
                                        popOverlay(entry.id)
                                        applyEdit(target.post, content)
                                    }
                                )
                            }
                        }
                    }
                }

                if (viewer != null) {
                    val target = viewer!!
                    ImageViewer(
                        images = target.images,
                        initialIndex = target.index,
                        title = target.title,
                        originBounds = target.originBounds,
                        onSaveCurrent = { image ->
                            performSaveWithQuality(
                                postId = target.postId,
                                images = listOf(image),
                                preferOriginal = !image.hasDistinctOriginal
                            )
                        },
                        onSaveOriginal = { image ->
                            performSaveWithQuality(
                                postId = target.postId,
                                images = listOf(image),
                                preferOriginal = true
                            )
                        },
                        onSaveAll = { images -> performSave(target.postId, images) },
                        onEdit = { image -> performEditImage(image) },
                        onShare = { image, action -> performShare(image, action) },
                        availableShareTargets = container.mediaSharer.availableTargets(),
                        onClose = { viewer = null }
                    )
                }

                if (videoTarget != null) {
                    val target = videoTarget!!
                    VideoPlayerScreen(
                        video = target.video,
                        title = target.title,
                        cookies = target.cookies,
                        downloading = videoSaving,
                        downloadProgress = videoSaveProgress,
                        inPipMode = inPipMode,
                        onDownload = { stream ->
                            performVideoSave(target.title, target.cookies, stream)
                        },
                        onSnackbar = { notify(it) },
                        onClose = { videoTarget = null },
                        httpClient = container.videoHttpClient,
                        videoCache = container.videoCache,
                        userAgent = container.mobileUserAgent
                    )
                }
                }
            }

            overflowTarget?.let { post ->
                val isOwnPost = session != null &&
                    post.user.id.trim().isNotEmpty() &&
                    post.user.id.trim() == session?.uid?.trim()
                com.openweibo.app.ui.components.SharePostOverflowDialog(
                    post = post,
                    isOwnPost = isOwnPost,
                    onDismiss = { overflowTarget = null },
                    onCopy = {
                        overflowTarget = null
                        val clipboard = container.appContext
                            .getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val rawCopy = post.text.ifBlank { post.retweet?.text.orEmpty() }
                            .ifBlank { post.webUrl }
                        val textToCopy = com.openweibo.app.data.WeiboText.displayPlain(rawCopy)
                        clipboard.setPrimaryClip(ClipData.newPlainText("微博正文", textToCopy))
                        notify("已复制微博内容")
                    },
                    onFreeSelectText = {
                        overflowTarget = null
                        val body = buildString {
                            if (post.text.isNotBlank()) {
                                append(com.openweibo.app.data.WeiboText.displayPlain(post.text))
                            }
                            val rtText = post.retweet?.text.orEmpty()
                            if (rtText.isNotBlank()) {
                                if (isNotEmpty()) append("\n\n//@${post.retweet?.user?.screenName.orEmpty()}：\n")
                                append(com.openweibo.app.data.WeiboText.displayPlain(rtText))
                            }
                        }
                        if (body.isNotBlank()) {
                            freeSelectTextTarget = body
                        }
                    },
                    onToggleFavorite = {
                        overflowTarget = null
                        val activeSession = container.sessionManager.current
                        if (activeSession == null || post.id.isBlank()) return@SharePostOverflowDialog
                        val nextFav = !post.favorited
                        container.postChanges.tryEmit(
                            PostChange.FavoriteToggled(post.id, nextFav)
                        )
                        scope.launch {
                            try {
                                container.api.setFavorite(activeSession, post.id, nextFav)
                                notify(if (nextFav) "已收藏微博" else "已取消收藏")
                            } catch (error: CancellationException) {
                                throw error
                            } catch (error: AuthenticationException) {
                                container.postChanges.tryEmit(
                                    PostChange.FavoriteToggled(post.id, !nextFav)
                                )
                                handleLoginExpired()
                            } catch (error: Exception) {
                                container.postChanges.tryEmit(
                                    PostChange.FavoriteToggled(post.id, !nextFav)
                                )
                                notify(error.message ?: if (nextFav) "收藏失败，请重试" else "取消收藏失败，请重试")
                            }
                        }
                    },
                    onShare = {
                        overflowTarget = null
                        val shareBody = buildString {
                            append("@").append(post.user.screenName).append("：")
                            append(com.openweibo.app.data.WeiboText.displayPlain(post.text).take(180))
                            if (post.webUrl.isNotBlank()) {
                                append("\n").append(post.webUrl)
                            }
                        }
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareBody)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        runCatching {
                            container.appContext.startActivity(
                                Intent.createChooser(sendIntent, "分享微博")
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }.onFailure {
                            notify("无法打开分享面板")
                        }
                    },
                    onSaveImages = {
                        overflowTarget = null
                        performSave(post.id, post.allImages)
                    },
                    onOpenInBrowser = {
                        overflowTarget = null
                        val url = post.webUrl
                        if (url.startsWith("https://")) {
                            runCatching {
                                container.appContext.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }.onFailure {
                                notify("无法打开浏览器")
                            }
                        }
                    },
                    onUnfollow = {
                        overflowTarget = null
                        val activeSession = container.sessionManager.current
                        if (activeSession == null || post.user.id.isBlank()) return@SharePostOverflowDialog
                        scope.launch {
                            try {
                                container.api.setFollowing(activeSession, post.user.id, follow = false)
                                notify("已取消关注 @${post.user.screenName}")
                            } catch (error: CancellationException) {
                                throw error
                            } catch (error: AuthenticationException) {
                                handleLoginExpired()
                            } catch (error: Exception) {
                                notify(error.message ?: "取消关注失败，请重试")
                            }
                        }
                    },
                    onMuteAuthor = {
                        overflowTarget = null
                        if (post.user.id.isNotBlank()) {
                            container.mutedUsersStore.mute(post.user.id)
                            notify("已屏蔽 @${post.user.screenName} 的微博")
                        }
                    },
                    onEdit = {
                        overflowTarget = null
                        requestEdit(post)
                    },
                    onDelete = {
                        overflowTarget = null
                        requestDelete(post)
                    }
                )
            }

            freeSelectTextTarget?.let { selectableText ->
                com.openweibo.app.ui.components.FreeSelectTextDialog(
                    text = selectableText,
                    onCopyAll = {
                        val clipboard = container.appContext
                            .getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("微博正文", selectableText))
                        freeSelectTextTarget = null
                        notify("已复制全部文字")
                    },
                    onDismiss = { freeSelectTextTarget = null }
                )
            }

            repostMenuTarget?.let { post ->
                ShareRepostMenuDialog(
                    showViewReposts = true,
                    onDismiss = { repostMenuTarget = null },
                    onFastRepost = {
                        repostMenuTarget = null
                        val activeSession = container.sessionManager.current ?: return@ShareRepostMenuDialog
                        scope.launch {
                            try {
                                container.api.repostStatus(activeSession, post.id, "", alsoComment = false)
                                notify("已快转这条微博")
                            } catch (error: CancellationException) {
                                throw error
                            } catch (error: AuthenticationException) {
                                handleLoginExpired()
                            } catch (error: Exception) {
                                notify(error.message ?: "快转失败，请重试")
                            }
                        }
                    },
                    onWriteRepost = {
                        repostMenuTarget = null
                        outerRepostDraft = ""
                        outerRepostAlsoComment = false
                        repostSheetTarget = post
                    },
                    onViewReposts = {
                        repostMenuTarget = null
                        openPost(post, DetailTab.Reposts, scrollToSection = true)
                    },
                    onShareSystem = {
                        repostMenuTarget = null
                        val shareBody = buildString {
                            append("@").append(post.user.screenName).append("：")
                            append(com.openweibo.app.data.WeiboText.displayPlain(post.text).take(180))
                            if (post.webUrl.isNotBlank()) {
                                append("\n").append(post.webUrl)
                            }
                        }
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareBody)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        runCatching {
                            container.appContext.startActivity(
                                Intent.createChooser(sendIntent, "分享微博")
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }.onFailure {
                            notify("无法打开分享面板")
                        }
                    }
                )
            }

            repostSheetTarget?.let { post ->
                ShareComposerSheet(
                    title = "转发 @${post.user.screenName} 的微博",
                    placeholder = "说点什么吧......（可留空直接转发）",
                    dualOptionLabel = "同时评论",
                    value = outerRepostDraft,
                    onValueChange = { outerRepostDraft = it },
                    dualChecked = outerRepostAlsoComment,
                    onDualCheckedChange = { outerRepostAlsoComment = it },
                    allowEmptySubmit = true,
                    submitting = outerRepostSubmitting,
                    onDismiss = { repostSheetTarget = null },
                    onSubmit = {
                        val activeSession = container.sessionManager.current ?: return@ShareComposerSheet
                        if (outerRepostSubmitting) return@ShareComposerSheet
                        outerRepostSubmitting = true
                        val content = outerRepostDraft
                        val alsoComment = outerRepostAlsoComment
                        scope.launch {
                            try {
                                container.api.repostStatus(
                                    session = activeSession,
                                    statusId = post.id,
                                    content = content,
                                    alsoComment = alsoComment
                                )
                                repostSheetTarget = null
                                outerRepostDraft = ""
                                outerRepostAlsoComment = false
                                notify(if (alsoComment) "已转发并同步评论" else "已转发这条微博")
                            } catch (error: CancellationException) {
                                throw error
                            } catch (error: AuthenticationException) {
                                repostSheetTarget = null
                                handleLoginExpired()
                            } catch (error: Exception) {
                                notify(error.message ?: "转发失败，请重试")
                            } finally {
                                outerRepostSubmitting = false
                            }
                        }
                    }
                )
            }

            manageTarget?.let { post ->
                PostManageDialog(
                    post = post,
                    onEdit = { requestEdit(post) },
                    onDelete = { requestDelete(post) },
                    onDismiss = { manageTarget = null }
                )
            }

            deleteTarget?.let { post ->
                DeletePostDialog(
                    post = post,
                    deleting = deleting,
                    onDismiss = { if (!deleting) deleteTarget = null },
                    onConfirm = { performDelete() }
                )
            }

            val dialogUpdate = if (showUpdateDialog) availableUpdate else null
            dialogUpdate?.let { update ->
                AlertDialog(
                    onDismissRequest = { showUpdateDialog = false },
                    containerColor = colors.surface,
                    titleContentColor = colors.text,
                    textContentColor = colors.textDim,
                    title = {
                        Text(
                            text = "发现新版本 v${update.latestVersion}",
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    text = {
                        Column {
                            Text(
                                text = "当前版本 v${update.currentVersion}",
                                color = colors.textFaint,
                                fontSize = 12.5.sp
                            )
                            if (update.releaseNotes.isNotBlank()) {
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = update.releaseNotes.take(400),
                                    color = colors.textDim,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp
                                )
                            }
                            Spacer(Modifier.height(14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(colors.accent)
                                        .clickable {
                                            showUpdateDialog = false
                                            val proxyUrl = UpdateChecker.proxyDownloadUrl(update.downloadUrl)
                                            if (!container.updateChecker.openDownloadInBrowser(proxyUrl)) {
                                                notify("无法打开浏览器，请手动访问 GitHub Releases 下载")
                                            }
                                        }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "代理加速下载",
                                        color = colors.onAccent,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(colors.surfaceAlt)
                                        .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                                        .clickable {
                                            showUpdateDialog = false
                                            if (!container.updateChecker.openDownloadInBrowser(update.downloadUrl)) {
                                                notify("无法打开浏览器，请手动访问 GitHub Releases 下载")
                                            }
                                        }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "GitHub 直连",
                                        color = colors.text,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showUpdateDialog = false }) {
                            Text("暂不更新")
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = {
                                container.settingsStore.setIgnoredUpdateVersion(update.latestVersion)
                                showUpdateDialog = false
                                notify("已忽略 v${update.latestVersion} 提醒")
                            }
                        ) {
                            Text("忽略此版本")
                        }
                    }
                )
            }

            AnimatedVisibility(
                visible = saving,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 82.dp)
                    .navigationBarsPadding()
            ) {
                SavingIndicator(done = saveDone, total = saveTotal)
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(bottom = snackbarBottom)
                    .navigationBarsPadding()
            ) { data ->
                AppSnackbar(data)
            }
        }
    }
}

@Composable
private fun MainScaffold(
    container: AppContainer,
    session: Session,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    overlayOpen: Boolean,
    viewerOpen: Boolean,
    onOpenImages: (String, List<WeiboImage>, Int, String) -> Unit,
    onSaveImages: (String, List<WeiboImage>) -> Unit,
    onOpenComments: (WeiboPost) -> Unit,
    onOpenReposts: (WeiboPost) -> Unit,
    onOpenVideo: (VideoPreview, String) -> Unit,
    onOpenUser: (WeiboUser) -> Unit,
    onOpenHotItem: (HotItem) -> Unit,
    onOpenFollowers: () -> Unit,
    onOpenFollowing: () -> Unit,
    onOpenHistory: () -> Unit,
    feedRefreshToken: Int,
    onCompose: () -> Unit,
    onOpenSearch: () -> Unit,
    onManagePost: (WeiboPost) -> Unit,
    onSnackbar: (String) -> Unit,
    onLoginExpired: () -> Unit,
    onLogout: () -> Unit,
    pendingMessageTarget: WeiboUser?,
    onPendingMessageConsumed: () -> Unit,
    pendingMainTab: MainTab?,
    onPendingMainTabConsumed: () -> Unit,
    darkTheme: Boolean,
    onOpenUserByUid: (String) -> Unit,
    currentVersion: String,
    latestVersion: String?,
    checkingUpdate: Boolean,
    onCheckUpdate: () -> Unit,
    mutedCount: Int,
    onClearMuted: () -> Unit,
    mutedKeywords: List<String>,
    onAddMutedKeyword: (String) -> Unit,
    onRemoveMutedKeyword: (String) -> Unit,
    onClearMutedKeywords: () -> Unit,
    onOpenFavorites: () -> Unit,
    cacheSizeLabel: String,
    onClearCache: () -> Unit
) {
    val colors = AppTheme.colors
    val hasUpdate = !latestVersion.isNullOrBlank()
    var tab by rememberSaveable { mutableStateOf(MainTab.Timeline) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val drawerScope = rememberCoroutineScope()
    val sessionGeneration by container.sessionManager.sessionGeneration.collectAsStateWithLifecycle()
    val sessionKey = "${session.uid}-$sessionGeneration"
    val feedViewModel: FeedViewModel = viewModel(
        key = "feed-$sessionKey",
        factory = FeedViewModel.factory(container)
    )
    val hotViewModel: HotSearchViewModel = viewModel(
        key = "hot-$sessionKey",
        factory = HotSearchViewModel.factory(container)
    )
    val messageViewModel: MessageViewModel = viewModel(
        key = "message-$sessionKey",
        factory = MessageViewModel.factory(container)
    )
    var chatThread by remember { mutableStateOf<Triple<String, String, String>?>(null) }

    LaunchedEffect(pendingMessageTarget) {
        val target = pendingMessageTarget ?: return@LaunchedEffect
        chatThread = Triple(target.id, target.screenName, target.avatarUrl)
        tab = MainTab.Chat
        onPendingMessageConsumed()
    }

    LaunchedEffect(pendingMainTab) {
        val target = pendingMainTab ?: return@LaunchedEffect
        tab = target
        onPendingMainTabConsumed()
    }

    BackHandler(enabled = drawerState.isOpen && !overlayOpen && !viewerOpen) {
        drawerScope.launch { drawerState.close() }
    }

    BackHandler(enabled = !drawerState.isOpen && (tab != MainTab.Timeline || chatThread != null) && !overlayOpen && !viewerOpen) {
        if (tab == MainTab.Chat && chatThread != null) {
            chatThread = null
        } else {
            chatThread = null
            tab = MainTab.Timeline
        }
    }

    LaunchedEffect(feedRefreshToken) {
        if (feedRefreshToken > 0) feedViewModel.refresh()
    }

    var bottomBarVisible by remember { mutableStateOf(true) }
    var feedScrollToTopToken by remember { mutableIntStateOf(0) }

    LaunchedEffect(tab) {
        bottomBarVisible = true
    }

    LaunchedEffect(tab, session.uid) {
        if (tab != MainTab.Account) return@LaunchedEffect
        try {
            val refreshed = container.api.refreshSessionCounts(session)
            if (refreshed != session) container.sessionManager.set(refreshed)
        } catch (error: CancellationException) {
            throw error
        } catch (_: AuthenticationException) {
            onLoginExpired()
        } catch (_: Exception) {
            // Keep the cached counts when the lightweight refresh fails.
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = tab == MainTab.Timeline && !overlayOpen && !viewerOpen,
        drawerContent = {
            ShareDrawerContent(
                session = session,
                darkTheme = darkTheme,
                latestVersion = latestVersion,
                onToggleDarkTheme = { enabled ->
                    onThemeModeChange(if (enabled) ThemeMode.Dark else ThemeMode.Light)
                },
                onOpenProfile = {
                    drawerScope.launch { drawerState.close() }
                    onOpenUser(session.toWeiboUser())
                },
                onOpenFollowing = {
                    drawerScope.launch { drawerState.close() }
                    onOpenFollowing()
                },
                onOpenFollowers = {
                    drawerScope.launch { drawerState.close() }
                    onOpenFollowers()
                },
                onOpenMessages = {
                    drawerScope.launch { drawerState.close() }
                    tab = MainTab.Chat
                },
                onOpenHot = {
                    drawerScope.launch { drawerState.close() }
                    tab = MainTab.Hot
                },
                onOpenHistory = {
                    drawerScope.launch { drawerState.close() }
                    onOpenHistory()
                },
                onCheckUpdate = {
                    drawerScope.launch { drawerState.close() }
                    onCheckUpdate()
                },
                onOpenSettings = {
                    drawerScope.launch { drawerState.close() }
                    tab = MainTab.Account
                }
            )
        }
    ) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = colors.bg,
        contentWindowInsets = WindowInsets.safeDrawing.only(
            WindowInsetsSides.Top + WindowInsetsSides.Horizontal
        )
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val refreshSoundEnabled by container.settingsStore.refreshSoundEnabled.collectAsStateWithLifecycle()
            val refreshSoundStyle by container.settingsStore.refreshSoundStyle.collectAsStateWithLifecycle()
            val themePreset by container.settingsStore.themePreset.collectAsStateWithLifecycle()
            val inChatThread = tab == MainTab.Chat && chatThread != null
            val nonFeedBottomPadding = if (tab == MainTab.Timeline || inChatThread) 0.dp else 62.dp
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = nonFeedBottomPadding)
                    .then(if (tab == MainTab.Timeline || inChatThread) Modifier else Modifier.navigationBarsPadding())
            ) {
                when (tab) {
                    MainTab.Timeline -> FeedScreen(
                        viewModel = feedViewModel,
                        onOpenImages = onOpenImages,
                        onSaveImages = onSaveImages,
                        onOpenComments = onOpenComments,
                        onOpenReposts = onOpenReposts,
                        onOpenVideo = onOpenVideo,
                        onOpenUser = onOpenUser,
                        currentUid = session.uid,
                        onManagePost = onManagePost,
                        onSnackbar = onSnackbar,
                        onLoginExpired = onLoginExpired,
                        onCompose = onCompose,
                        onOpenSearch = onOpenSearch,
                        onOpenDrawer = {
                            drawerScope.launch { drawerState.open() }
                        },
                        onOpenMyPosts = { onOpenUser(session.toWeiboUser()) },
                        hasUpdate = hasUpdate,
                        onRefreshSound = {
                            if (refreshSoundEnabled) {
                                container.refreshSoundPlayer.play(refreshSoundStyle)
                            }
                        },
                        scrollToTopToken = feedScrollToTopToken,
                        bottomBarVisible = bottomBarVisible,
                        onBottomBarVisibilityChange = { bottomBarVisible = it }
                    )

                    MainTab.Hot -> HotSearchScreen(
                        viewModel = hotViewModel,
                        onOpenItem = onOpenHotItem,
                        onOpenSearch = onOpenSearch,
                        onSnackbar = onSnackbar,
                        onLoginExpired = onLoginExpired
                    )

                    MainTab.Chat -> {
                        val peer = chatThread
                        if (peer == null) {
                            MessageScreen(
                                viewModel = messageViewModel,
                                onOpenThread = { uid, name, avatar ->
                                    chatThread = Triple(uid, name, avatar)
                                },
                                onOpenNotificationPost = { item ->
                                    item.post?.let { post ->
                                        onOpenComments(post)
                                    }
                                },
                                onOpenUserByUid = onOpenUserByUid,
                                onLoginExpired = onLoginExpired
                            )
                        } else {
                            key(peer.first) {
                                val threadViewModel: ChatThreadViewModel = viewModel(
                                    key = "chat-${peer.first}-$sessionKey",
                                    factory = ChatThreadViewModel.factory(
                                        container,
                                        peer.first,
                                        peer.second,
                                        peer.third
                                    )
                                )
                                ChatThreadScreen(
                                    viewModel = threadViewModel,
                                    onBack = { chatThread = null },
                                    onSnackbar = onSnackbar,
                                    onLoginExpired = onLoginExpired
                                )
                            }
                        }
                    }

                    MainTab.Account -> {
                        val fontSizeScale by container.settingsStore.fontSizeScale.collectAsStateWithLifecycle()
                        AccountScreen(
                            session = session,
                            themeMode = themeMode,
                            themePreset = themePreset,
                            onThemePresetChange = { container.settingsStore.setThemePreset(it) },
                            fontSizeScale = fontSizeScale,
                            onFontSizeScaleChange = { container.settingsStore.setFontSizeScale(it) },
                            currentVersion = currentVersion,
                            latestVersion = latestVersion,
                            checkingUpdate = checkingUpdate,
                            onCheckUpdate = onCheckUpdate,
                            mutedCount = mutedCount,
                            onClearMuted = onClearMuted,
                            mutedKeywords = mutedKeywords,
                            onAddMutedKeyword = onAddMutedKeyword,
                            onRemoveMutedKeyword = onRemoveMutedKeyword,
                            onClearMutedKeywords = onClearMutedKeywords,
                            cacheSizeLabel = cacheSizeLabel,
                            onClearCache = onClearCache,
                            refreshSoundEnabled = refreshSoundEnabled,
                            onRefreshSoundChange = { enabled ->
                                container.settingsStore.setRefreshSoundEnabled(enabled)
                                if (enabled) container.refreshSoundPlayer.play(refreshSoundStyle)
                            },
                            refreshSoundStyle = refreshSoundStyle,
                            onRefreshSoundStyleChange = { style ->
                                container.settingsStore.setRefreshSoundStyle(style)
                                container.refreshSoundPlayer.play(style)
                            },
                            onThemeModeChange = onThemeModeChange,
                            onOpenProfile = { onOpenUser(session.toWeiboUser()) },
                            onOpenFavorites = onOpenFavorites,
                            onOpenFollowers = onOpenFollowers,
                            onOpenFollowing = onOpenFollowing,
                            onLogout = onLogout
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = bottomBarVisible && !inChatThread,
                enter = slideInVertically(
                    animationSpec = tween(durationMillis = 220),
                    initialOffsetY = { it }
                ),
                exit = slideOutVertically(
                    animationSpec = tween(durationMillis = 200),
                    targetOffsetY = { it }
                ),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                MainBottomBar(
                    selected = tab,
                    hasUpdate = hasUpdate,
                    onSelect = { target ->
                        tab = target
                        when (target) {
                            MainTab.Timeline -> {
                                feedScrollToTopToken += 1
                                feedViewModel.refresh()
                            }
                            MainTab.Chat -> {
                                if (chatThread == null) {
                                    messageViewModel.refreshCurrent()
                                }
                            }
                            MainTab.Hot -> {
                                hotViewModel.refresh()
                            }
                            MainTab.Account -> Unit
                        }
                    }
                )
            }
        }
    }
    }
}

@Composable
private fun ShareDrawerContent(
    session: Session,
    darkTheme: Boolean,
    latestVersion: String?,
    onToggleDarkTheme: (Boolean) -> Unit,
    onOpenProfile: () -> Unit,
    onOpenFollowing: () -> Unit,
    onOpenFollowers: () -> Unit,
    onOpenMessages: () -> Unit,
    onOpenHot: () -> Unit,
    onOpenHistory: () -> Unit,
    onCheckUpdate: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val colors = AppTheme.colors
    ModalDrawerSheet(
        modifier = Modifier.width(300.dp),
        drawerContainerColor = colors.surface,
        windowInsets = WindowInsets(0, 0, 0, 0)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color(0xFFB38896),
                                Color(0xFF8C7AA9),
                                Color(0xFF7B6EA8)
                            )
                        )
                    )
                    .clickable(onClick = onOpenProfile)
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 22.dp)
            ) {
                Column {
                    Avatar(
                        url = session.avatarUrl,
                        name = session.screenName,
                        size = 56.dp,
                        modifier = Modifier
                            .clip(CircleShape)
                            .border(2.dp, Color.White.copy(alpha = 0.65f), CircleShape)
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = session.screenName,
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = session.description.ifBlank { "点击查看个人主页" },
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            ShareDrawerRow(
                icon = Icons.Outlined.PersonOutline,
                label = "我的主页",
                onClick = onOpenProfile
            )
            ShareDrawerRow(
                icon = Icons.Outlined.PeopleOutline,
                label = "我的关注",
                onClick = onOpenFollowing
            )
            ShareDrawerRow(
                icon = Icons.Outlined.Group,
                label = "我的粉丝",
                onClick = onOpenFollowers
            )
            ShareDrawerRow(
                icon = Icons.Outlined.ChatBubbleOutline,
                label = "我的消息与评论",
                onClick = onOpenMessages
            )
            ShareDrawerRow(
                icon = Icons.Outlined.Whatshot,
                label = "热门搜索",
                onClick = onOpenHot
            )
            ShareDrawerRow(
                icon = Icons.Outlined.History,
                label = "浏览历史",
                onClick = onOpenHistory
            )
            Spacer(Modifier.height(6.dp))
            Hairline(color = colors.borderSoft)
            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleDarkTheme(!darkTheme) }
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.DarkMode,
                    contentDescription = "夜间模式",
                    tint = colors.textDim,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(22.dp))
                Text(
                    text = "夜间模式",
                    color = colors.text,
                    fontSize = 15.sp,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = darkTheme,
                    onCheckedChange = onToggleDarkTheme,
                    colors = com.openweibo.app.ui.components.appSwitchColors()
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onCheckUpdate)
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.SystemUpdate,
                    contentDescription = "检查更新",
                    tint = colors.textDim,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(22.dp))
                Text(
                    text = "检查更新",
                    color = colors.text,
                    fontSize = 15.sp,
                    modifier = Modifier.weight(1f)
                )
                if (!latestVersion.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(colors.danger)
                    )
                }
            }
            ShareDrawerRow(
                icon = Icons.Outlined.Settings,
                label = "账号与设置",
                onClick = onOpenSettings
            )
            Spacer(Modifier.height(20.dp).navigationBarsPadding())
        }
    }
}

@Composable
private fun ShareDrawerRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val colors = AppTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = colors.textDim,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(22.dp))
        Text(
            text = label,
            color = colors.text,
            fontSize = 15.sp
        )
    }
}

@Composable
private fun MainBottomBar(
    selected: MainTab,
    hasUpdate: Boolean,
    onSelect: (MainTab) -> Unit
) {
    val colors = AppTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.chrome)
    ) {
        Hairline(color = colors.borderSoft)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(60.dp)
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MainTab.entries.forEach { tab ->
                val active = tab == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(horizontal = 4.dp)
                        .clip(CircleShape)
                        .background(
                            if (active) colors.accent.copy(alpha = if (colors.isDark) 0.20f else 0.13f)
                            else Color.Transparent
                        )
                        .clickable { onSelect(tab) },
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = if (active) colors.accent else colors.textDim,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            color = if (active) colors.accent else colors.textDim,
                            fontSize = 10.5.sp,
                            lineHeight = 13.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SavingIndicator(done: Int, total: Int) {
    val colors = AppTheme.colors
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(colors.surfaceRaised)
            .border(0.5.dp, colors.border, CircleShape)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(13.dp),
            color = colors.accent,
            strokeWidth = 1.6.dp
        )
        Spacer(Modifier.size(8.dp))
        Text(
            text = "正在保存原图",
            style = monoStyle(11.5, letterSpacing = 0.2),
            color = colors.text
        )
        if (total > 0) {
            Spacer(Modifier.size(9.dp))
            Box(
                modifier = Modifier
                    .size(width = 1.dp, height = 10.dp)
                    .background(colors.border)
            )
            Spacer(Modifier.size(9.dp))
            Text(
                text = "$done/$total",
                style = monoStyle(8.5, letterSpacing = 0.5),
                color = colors.textFaint
            )
        }
    }
}

private fun saveMessage(result: SaveResult): String {
    return when {
        result.saved > 0 && result.failed == 0 ->
            "已保存 ${result.saved} 张原图到系统相册"

        result.saved > 0 ->
            "已保存 ${result.saved} 张，${result.failed} 张失败" +
                (result.firstError?.let { "：$it" } ?: "")

        else ->
            "原图保存失败" + (result.firstError?.let { "：$it" } ?: "")
    }
}

private fun Session.toWeiboUser(): WeiboUser = WeiboUser(
    id = uid,
    screenName = screenName,
    avatarUrl = avatarUrl,
    verified = verified,
    followersCount = followersCount,
    followingCount = followingCount,
    statusesCount = statusesCount,
    description = description
)

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun dirSizeBytes(file: File?): Long {
    if (file == null || !file.exists()) return 0L
    if (file.isFile) return file.length()
    var sum = 0L
    file.listFiles()?.forEach { child ->
        sum += dirSizeBytes(child)
    }
    return sum
}

private fun formatCacheSize(bytes: Long): String {
    if (bytes <= 0L) return "0 KB"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.0f KB", kb.coerceAtLeast(1.0))
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
    val gb = mb / 1024.0
    return String.format(Locale.US, "%.2f GB", gb)
}

private fun resolveSharedMedia(context: Context, uris: List<Uri>): List<MediaFile> {
    val resolver = context.contentResolver
    return uris.mapNotNull { uri ->
        runCatching {
            var name = uri.lastPathSegment?.substringAfterLast('/').orEmpty()
            var size = -1L
            resolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                        name = cursor.getString(nameIdx).orEmpty()
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        size = cursor.getLong(sizeIdx)
                    }
                }
            }
            if (size <= 0L) {
                size = resolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
            }
            val mime = resolver.getType(uri).orEmpty().ifBlank { "image/jpeg" }
            if (name.isBlank()) {
                name = if (mime.startsWith("video/")) "shared_video.mp4" else "shared_image.jpg"
            }
            MediaFile(
                uri = uri,
                name = name,
                mimeType = mime,
                size = size
            )
        }.getOrNull()
    }
}
