package com.openweibo.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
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
        handleShareIntent(intent)
        setContent {
            OpenWeiboRoot(
                container = container,
                incomingSharedUris = sharedUris,
                onSharedUrisConsumed = { sharedUris = emptyList() }
            )
        }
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
        handleShareIntent(intent)
    }

    private fun handleShareIntent(intent: Intent?) {
        if (intent == null) return
        val extracted = when (intent.action) {
            Intent.ACTION_SEND -> {
                listOfNotNull(intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java))
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
            }
            else -> emptyList()
        }
        if (extracted.isNotEmpty()) {
            sharedUris = extracted
        }
    }
}
