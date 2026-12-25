package com.openweibo.app.ui.login

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.openweibo.app.AppContainer
import com.openweibo.app.data.AuthenticationException
import com.openweibo.app.data.Session
import com.openweibo.app.data.WeiboSecurity
import com.openweibo.app.ui.components.BrandMark
import com.openweibo.app.ui.components.Hairline
import com.openweibo.app.ui.components.IconAction
import com.openweibo.app.ui.components.MonoLabel
import com.openweibo.app.ui.components.OutlineButton
import com.openweibo.app.ui.theme.AppTheme
import com.openweibo.app.ui.theme.monoStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val LOGIN_URL =
    "https://passport.weibo.com/sso/signin?entry=wapsso&source=wapssowb&url=https%3A%2F%2Fm.weibo.cn"

private val LOGIN_SUB_COOKIE_REGEX = Regex("(?:^|;\\s*)SUB=([^;\\s]+)")
private val LOGIN_SUBP_COOKIE_REGEX = Regex("(?:^|;\\s*)SUBP=([^;\\s]+)")
private val LOGIN_SSO_STATE_REGEX = Regex("(?:^|;\\s*)SSOLoginState=([^;\\s]+)")
private val LOGIN_MLOGIN_REGEX = Regex("(?:^|;\\s*)MLOGIN=1(?:;|$)")

private fun hasLoginCookie(cookies: String): Boolean =
    LOGIN_SUB_COOKIE_REGEX.find(cookies)?.groupValues?.getOrNull(1)?.isNotBlank() == true

private fun hasAuthenticatedSessionCookie(cookies: String): Boolean {
    if (!hasLoginCookie(cookies)) return false
    return LOGIN_SUBP_COOKIE_REGEX.containsMatchIn(cookies) ||
        LOGIN_SSO_STATE_REGEX.containsMatchIn(cookies) ||
        LOGIN_MLOGIN_REGEX.containsMatchIn(cookies)
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LoginScreen(
    container: AppContainer,
    onAuthenticated: (Session) -> Unit,
    onSnackbar: (String) -> Unit
) {
    val colors = AppTheme.colors
    val scope = rememberCoroutineScope()
    val cookieManager = remember { CookieManager.getInstance() }

    var webView by remember { mutableStateOf<WebView?>(null) }
    var progress by remember { mutableIntStateOf(0) }
    var pageTitle by remember { mutableStateOf("正在打开微博登录") }
    var currentUrl by remember { mutableStateOf(LOGIN_URL) }
    var validating by remember { mutableStateOf(false) }
    var showBlockingOverlay by remember { mutableStateOf(false) }
    var autoCheckToken by remember { mutableIntStateOf(0) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var lastFailedCookies by remember { mutableStateOf<String?>(null) }

    fun readCookies(): Pair<String, String> {
        val mWeibo = cookieManager.getCookie("https://m.weibo.cn/")
            ?: cookieManager.getCookie("https://m.weibo.cn")
            ?: ""
        val weiboCn = cookieManager.getCookie("https://weibo.cn/")
            ?: cookieManager.getCookie("https://weibo.cn")
            ?: ""
        val mobile = mWeibo.ifBlank { weiboCn }
        val desktop = cookieManager.getCookie("https://weibo.com/")
            ?: cookieManager.getCookie("https://weibo.com")
            ?: ""
        return mobile to desktop
    }

    fun verifyLogin(manualRetry: Boolean, silentBackground: Boolean = false) {
        if (validating) return
        val (mobileCookies, desktopCookies) = readCookies()
        val effectiveCookies = mobileCookies.ifBlank { desktopCookies }
        val landed = isWeiboLandingUrl(currentUrl)
        val hasCreds = if (manualRetry || landed) {
            hasLoginCookie(effectiveCookies)
        } else {
            hasAuthenticatedSessionCookie(effectiveCookies)
        }
        if (effectiveCookies.isBlank() || !hasCreds) {
            if (manualRetry) {
                errorMessage = "还没有检测到登录凭证，请在页面内完成微博登录。"
            }
            return
        }
        val fingerprint = "$mobileCookies||$desktopCookies"
        if (!manualRetry && fingerprint == lastFailedCookies) return

        validating = true
        showBlockingOverlay = manualRetry || !silentBackground || landed
        if (!silentBackground) {
            errorMessage = null
        }
        scope.launch {
            try {
                cookieManager.flush()
                val session = container.api.validateLogin(effectiveCookies, desktopCookies)
                WeiboSecurity.clearWebViewSession()
                onAuthenticated(session)
            } catch (error: Exception) {
                lastFailedCookies = fingerprint
                if (manualRetry || landed) {
                    errorMessage = when (error) {
                        is AuthenticationException -> "检测到登录状态但校验未通过，请稍候或点击重试。"
                        else -> error.message ?: "登录校验失败，请重试。"
                    }
                }
            } finally {
                validating = false
                showBlockingOverlay = false
            }
        }
    }

    // Immediate check when WebView signals page/route changes onto a Weibo landing page.
    LaunchedEffect(autoCheckToken) {
        if (autoCheckToken <= 0) return@LaunchedEffect
        lastFailedCookies = null
        delay(650)
        verifyLogin(manualRetry = false, silentBackground = false)
    }

    // Lightweight background observer for SPA/SMS/QR logins that write authenticated
    // cookies without triggering a full page navigation. Runs silently while still on
    // passport/captcha pages so it never steals touch focus or interrupts verification.
    LaunchedEffect(Unit) {
        while (true) {
            delay(1500)
            if (!validating) {
                val (mobile, desktop) = readCookies()
                val combined = mobile.ifBlank { desktop }
                val landed = isWeiboLandingUrl(currentUrl)
                val ready = if (landed) {
                    hasLoginCookie(combined)
                } else {
                    !isVerificationPageUrl(currentUrl) && hasAuthenticatedSessionCookie(combined)
                }
                if (ready) {
                    verifyLogin(manualRetry = false, silentBackground = !landed)
                }
            }
        }
    }

    DisposableEffect(Unit) {
        cookieManager.setAcceptCookie(true)
        onDispose {
            webView?.stopLoading()
            webView?.destroy()
            webView = null
        }
    }

    BackHandler(enabled = webView?.canGoBack() == true) {
        webView?.goBack()
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
    ) {
        val wide = maxWidth >= 820.dp
        Column(Modifier.fillMaxSize()) {
            LoginTopBar(
                pageTitle = pageTitle,
                progress = progress,
                compact = !wide,
                onReload = {
                    errorMessage = null
                    lastFailedCookies = null
                    webView?.reload()
                }
            )
            if (progress in 1..99) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(colors.borderSoft)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress / 100f)
                            .height(2.dp)
                            .background(colors.accent)
                    )
                }
            } else {
                Hairline()
            }

            if (wide) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    LoginManifesto(
                        modifier = Modifier
                            .width(330.dp)
                            .fillMaxHeight()
                    )
                    LoginWebSurface(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        rounded = true,
                        errorMessage = errorMessage,
                        onRetryVerify = { verifyLogin(manualRetry = true) },
                        webViewContent = {
                            LoginWebView(
                                cookieManager = cookieManager,
                                onProgress = { progress = it },
                                onTitle = { pageTitle = it },
                                onUrlChanged = { currentUrl = it },
                                onWebView = { webView = it },
                                onNavigationSignal = { autoCheckToken++ }
                            )
                        }
                    )
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    LoginWebSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        rounded = false,
                        errorMessage = errorMessage,
                        onRetryVerify = { verifyLogin(manualRetry = true) },
                        webViewContent = {
                            LoginWebView(
                                cookieManager = cookieManager,
                                onProgress = { progress = it },
                                onTitle = { pageTitle = it },
                                onUrlChanged = { currentUrl = it },
                                onWebView = { webView = it },
                                onNavigationSignal = { autoCheckToken++ }
                            )
                        }
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.chrome)
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "登录完成后将自动进入，凭证仅加密保存在本机。",
                            color = colors.textFaint,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp
                        )
                    }
                }
            }
        }

        if (showBlockingOverlay) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.54f)),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.surfaceRaised)
                        .border(0.5.dp, colors.border, RoundedCornerShape(16.dp))
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = colors.accent,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = "登录成功，正在验证会话…",
                        color = colors.text,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun LoginTopBar(
    pageTitle: String,
    progress: Int,
    compact: Boolean,
    onReload: () -> Unit
) {
    val colors = AppTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.chrome)
            .padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BrandMark(size = 34.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (compact) "登录微博" else "OpenWeibo",
                color = colors.text,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (compact) {
                    pageTitle.take(36).ifBlank { "weibo.com" }
                } else {
                    "简洁 · 按时间排序的微博客户端"
                },
                color = colors.textFaint,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (!compact) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.surfaceAlt)
                    .padding(horizontal = 11.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (progress in 1..99) colors.highlight else colors.success)
                )
                Spacer(Modifier.width(6.dp))
                MonoLabel("本地加密会话", color = colors.textDim, size = 11)
            }
            Spacer(Modifier.width(6.dp))
        }
        IconAction(
            icon = Icons.Outlined.Refresh,
            contentDescription = "重新加载登录页",
            onClick = onReload,
            tint = colors.textDim,
            iconSize = 20.dp
        )
    }
}

@Composable
private fun LoginWebSurface(
    rounded: Boolean,
    errorMessage: String?,
    onRetryVerify: () -> Unit,
    modifier: Modifier = Modifier,
    webViewContent: @Composable () -> Unit
) {
    val colors = AppTheme.colors
    val shape = if (rounded) RoundedCornerShape(20.dp) else RoundedCornerShape(0.dp)
    Column(
        modifier = modifier
            .then(
                if (rounded) {
                    Modifier
                        .clip(shape)
                        .background(colors.surface)
                        .border(0.5.dp, colors.borderSoft, shape)
                } else {
                    Modifier.background(colors.surface)
                }
            )
    ) {
        AnimatedVisibility(visible = !errorMessage.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.dangerSoft)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = errorMessage.orEmpty(),
                    color = colors.danger,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    modifier = Modifier.weight(1f)
                )
                OutlineButton(
                    label = "重试",
                    onClick = onRetryVerify
                )
            }
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            webViewContent()
        }
    }
}

@Composable
private fun LoginManifesto(modifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(colors.surface)
            .border(0.5.dp, colors.borderSoft, RoundedCornerShape(24.dp))
            .padding(24.dp)
    ) {
        Text(
            text = "把微博，\n还给自己。",
            color = colors.text,
            fontSize = 31.sp,
            lineHeight = 40.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = "一个按发布时间排序、没有算法噪音的现代第三方微博客户端。",
            color = colors.textDim,
            fontSize = 14.sp,
            lineHeight = 22.sp
        )
        Spacer(Modifier.height(28.dp))
        Hairline()
        Spacer(Modifier.height(18.dp))
        ManifestLine("01", "关注时间线严格按时间排列")
        ManifestLine("02", "实时热搜，支持七个分类")
        ManifestLine("03", "单图原图保存，一键保存正文全部原图")
        ManifestLine("04", "应用内视频播放与 GIF 动图")
        Spacer(Modifier.weight(1f))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surfaceAlt)
                .padding(14.dp)
        ) {
            Icon(
                Icons.Outlined.Lock,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = "登录在微博官方页面完成，成功后自动进入。会话 Cookie 使用 Android Keystore 加密，仅保存在本机。",
                color = colors.textDim,
                fontSize = 12.sp,
                lineHeight = 18.sp
            )
        }
    }
}

@Composable
private fun ManifestLine(number: String, text: String) {
    val colors = AppTheme.colors
    Row(
        modifier = Modifier.padding(bottom = 12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = number,
            style = monoStyle(11.5, FontWeight.SemiBold, 0.2),
            color = colors.accent
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = text,
            color = colors.textDim,
            fontSize = 13.5.sp,
            lineHeight = 19.sp
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun LoginWebView(
    cookieManager: CookieManager,
    onProgress: (Int) -> Unit,
    onTitle: (String) -> Unit,
    onUrlChanged: (String) -> Unit,
    onWebView: (WebView) -> Unit,
    onNavigationSignal: () -> Unit
) {
    val context = LocalContext.current
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = {
            WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setBackgroundColor(android.graphics.Color.WHITE)
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    javaScriptCanOpenWindowsAutomatically = true
                    setSupportMultipleWindows(false)
                    loadsImagesAutomatically = true
                    useWideViewPort = true
                    loadWithOverviewMode = true
                    allowFileAccess = false
                    allowContentAccess = false
                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    mediaPlaybackRequiresUserGesture = true
                    val nativeUa = WeiboSecurity.stripWebViewMarker(userAgentString.orEmpty())
                    if (nativeUa.isNotBlank()) {
                        userAgentString = nativeUa
                    }
                }
                cookieManager.setAcceptCookie(true)
                cookieManager.setAcceptThirdPartyCookies(this, true)
                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                        onProgress(newProgress)
                    }

                    override fun onReceivedTitle(view: WebView?, title: String?) {
                        if (!title.isNullOrBlank()) onTitle(title)
                    }
                }
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val uri = request?.url ?: return false
                        // Never block subframe/iframe navigations (e.g. Weibo Shield / GeeTest CAPTCHA frames).
                        if (!request.isForMainFrame) return false
                        val scheme = uri.scheme?.lowercase().orEmpty()
                        if (scheme == "javascript" || scheme == "about") return false
                        if (scheme == "http") {
                            val upgraded = uri.buildUpon().scheme("https").build()
                            if (WeiboSecurity.isTrustedLoginNavigationUrl(upgraded)) {
                                view?.loadUrl(upgraded.toString())
                                return true
                            }
                            return true
                        }
                        return !WeiboSecurity.isTrustedLoginNavigationUrl(uri)
                    }

                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                        onProgress(5)
                        if (!url.isNullOrBlank()) onUrlChanged(url)
                    }

                    override fun doUpdateVisitedHistory(
                        view: WebView?,
                        url: String?,
                        isReload: Boolean
                    ) {
                        super.doUpdateVisitedHistory(view, url, isReload)
                        if (!url.isNullOrBlank()) onUrlChanged(url)
                        cookieManager.flush()
                        if (isWeiboLandingUrl(url)) onNavigationSignal()
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        onProgress(100)
                        if (!url.isNullOrBlank()) onUrlChanged(url)
                        cookieManager.flush()
                        if (isWeiboLandingUrl(url)) onNavigationSignal()
                    }
                }
                onWebView(this)
                loadUrl(LOGIN_URL)
            }
        }
    )
}

private fun isVerificationPageUrl(url: String?): Boolean {
    val lower = url?.lowercase().orEmpty()
    if (lower.isBlank()) return false
    return lower.contains("captcha") ||
        lower.contains("security.weibo") ||
        lower.contains("/verify") ||
        lower.contains("geetest")
}

private fun isWeiboLandingUrl(url: String?): Boolean {
    val uri = url?.let { android.net.Uri.parse(it) } ?: return false
    if (!uri.scheme.equals("https", ignoreCase = true)) return false
    val host = uri.host.orEmpty().lowercase()
    if (host.contains("passport") || host.contains("security") || host.contains("captcha")) {
        return false
    }
    return host == "m.weibo.cn" ||
        host.endsWith(".weibo.cn") ||
        host == "weibo.com" ||
        host.endsWith(".weibo.com")
}
