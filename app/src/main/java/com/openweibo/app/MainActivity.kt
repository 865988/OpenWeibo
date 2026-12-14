package com.openweibo.app

import android.app.PictureInPictureParams
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.openweibo.app.ui.OpenWeiboRoot

class MainActivity : ComponentActivity() {

    private val container: AppContainer
        get() = (application as OpenWeiboApp).container

    private var sharedUris by mutableStateOf<List<Uri>>(emptyList())
    private var incomingWeiboUrl by mutableStateOf<String?>(null)
    var inPipMode by mutableStateOf(false)
        private set

    /** Registered by VideoPlayerScreen when active so Home press can auto-enter PiP. */
    var pipAspectProvider: (() -> Pair<Int, Int>?)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )
        enableHighRefreshRate()
        handleIncomingIntent(intent)
        setContent {
            OpenWeiboRoot(
                container = container,
                incomingSharedUris = sharedUris,
                onSharedUrisConsumed = { sharedUris = emptyList() },
                incomingWeiboUrl = incomingWeiboUrl,
                onWeiboUrlConsumed = { incomingWeiboUrl = null },
                inPipMode = inPipMode
            )
        }
    }

    fun enterPipMode(width: Int = 16, height: Int = 9): Boolean {
        return runCatching {
            val w = if (width > 0) width else 16
            val h = if (height > 0) height else 9
            // Android PiP requires aspect ratio between 1/2.39 and 2.39/1.
            val ratio = (w.toFloat() / h.toFloat()).coerceIn(0.45f, 2.35f)
            val rational = Rational((ratio * 1000).toInt(), 1000)
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(rational)
                .build()
            enterPictureInPictureMode(params)
        }.getOrDefault(false)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val aspect = pipAspectProvider?.invoke() ?: return
        enterPipMode(aspect.first, aspect.second)
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPipMode = isInPictureInPictureMode
    }

    private fun enableHighRefreshRate() {
        runCatching {
            val currentDisplay = display ?: return
            val currentMode = currentDisplay.mode
            val highestMode = currentDisplay.supportedModes
                .filter {
                    it.physicalWidth == currentMode.physicalWidth &&
                        it.physicalHeight == currentMode.physicalHeight
                }
                .maxByOrNull { it.refreshRate }
                ?: return
            window.attributes = window.attributes.apply {
                preferredDisplayModeId = highestMode.modeId
                preferredRefreshRate = highestMode.refreshRate
            }
            window.frameRateBoostOnTouchEnabled = true
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_VIEW -> {
                val url = intent.dataString?.trim().orEmpty()
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    incomingWeiboUrl = url
                }
            }
            Intent.ACTION_SEND -> {
                val uri = intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                if (uri != null) sharedUris = listOf(uri)
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val uris = intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
                if (uris.isNotEmpty()) sharedUris = uris
            }
        }
    }
}
