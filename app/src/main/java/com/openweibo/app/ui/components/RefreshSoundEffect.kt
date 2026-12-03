package com.openweibo.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

val LocalRefreshSound = staticCompositionLocalOf<() -> Unit> { {} }

/**
 * Plays the refresh chime whenever [isRefreshing] transitions from true to false.
 */
@Composable
fun PlayRefreshSoundOnComplete(isRefreshing: Boolean) {
    val playSound = LocalRefreshSound.current
    var wasRefreshing by remember { mutableStateOf(false) }
    LaunchedEffect(isRefreshing) {
        if (wasRefreshing && !isRefreshing) {
            playSound()
        }
        wasRefreshing = isRefreshing
    }
}
