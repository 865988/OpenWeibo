package com.openweibo.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.openweibo.app.data.WeiboUser
import com.openweibo.app.ui.theme.AppTheme
import kotlin.math.hypot
import kotlin.math.max

data class AvatarLaunchOrigin(
    val userId: String,
    val avatarUrl: String,
    val screenName: String,
    val boundsInRoot: Rect
)

class AvatarLaunchOriginStore {
    private var pending: AvatarLaunchOrigin? = null

    fun record(user: WeiboUser, boundsInRoot: Rect?) {
        if (boundsInRoot == null || boundsInRoot.isEmpty || user.id.isBlank()) return
        pending = AvatarLaunchOrigin(
            userId = user.id,
            avatarUrl = user.avatarUrl,
            screenName = user.screenName,
            boundsInRoot = boundsInRoot
        )
    }

    fun consumeFor(userId: String): AvatarLaunchOrigin? {
        val current = pending
        pending = null
        return current?.takeIf { it.userId == userId }
    }
}

val LocalAvatarLaunchOrigin = staticCompositionLocalOf { AvatarLaunchOriginStore() }

class ImageLaunchOriginStore {
    private var pendingBounds: Map<Int, Rect> = emptyMap()

    fun record(boundsByIndex: Map<Int, Rect>) {
        if (boundsByIndex.isEmpty()) return
        pendingBounds = boundsByIndex
    }

    fun consume(): Map<Int, Rect> {
        val current = pendingBounds
        pendingBounds = emptyMap()
        return current
    }
}

val LocalImageLaunchOrigin = staticCompositionLocalOf { ImageLaunchOriginStore() }

private val EmphasizedDecelerate = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)
private val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0.0f, 0.2f, 1.0f)

/**
 * Right-to-left page slide-over transition on enter, and left-to-right slide-out on exit,
 * with a dimmed scrim over the underlying screen and rounded leading corners during motion.
 * All per-frame work runs in the draw/graphicsLayer phase for zero-recomposition 120Hz motion.
 */
@Composable
fun SlideOverOverlayContainer(
    isClosing: Boolean,
    onDismissed: () -> Unit,
    content: @Composable () -> Unit
) {
    val progress = remember { Animatable(0f) }
    val density = LocalDensity.current
    val maxCornerPx = remember(density) { with(density) { 28.dp.toPx() } }
    val maxElevationPx = remember(density) { with(density) { 18.dp.toPx() } }

    LaunchedEffect(isClosing) {
        if (!isClosing) {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 320, easing = EmphasizedDecelerate)
            )
        } else {
            progress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 260, easing = EmphasizedAccelerate)
            )
            onDismissed()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val p = progress.value
                    if (p > 0.001f) {
                        drawRect(Color.Black.copy(alpha = 0.24f * p))
                    }
                }
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = progress.value
                    translationX = size.width * (1f - p)
                    if (p < 0.999f) {
                        val cornerFactor = 1f - ((p - 0.85f) / 0.15f).coerceIn(0f, 1f)
                        val radiusPx = maxCornerPx * cornerFactor
                        shape = RoundedCornerShape(
                            topStart = radiusPx,
                            bottomStart = radiusPx,
                            topEnd = 0f,
                            bottomEnd = 0f
                        )
                        clip = true
                        shadowElevation = maxElevationPx * cornerFactor
                    } else {
                        clip = false
                        shadowElevation = 0f
                    }
                }
        ) {
            content()
        }
    }
}

private class CircularRevealShape(
    private val center: Offset,
    private val radius: Float
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val path = Path().apply {
            addOval(Rect(center = center, radius = radius.coerceAtLeast(1f)))
        }
        return Outline.Generic(path)
    }
}

/**
 * Shared-avatar hero flight + circular reveal transition for user profile pages:
 * the tapped avatar flies up to the profile header while the profile content expands
 * outward in a circle around it (and reverses on exit).
 * All per-frame motion runs in draw/graphicsLayer without per-frame recomposition or relayout.
 */
@Composable
fun ProfileCircularRevealContainer(
    user: WeiboUser,
    originBounds: Rect?,
    targetAvatarBounds: Rect?,
    isClosing: Boolean,
    onDismissed: () -> Unit,
    content: @Composable (hideAvatar: Boolean) -> Unit
) {
    val progress = remember { Animatable(0f) }
    val density = LocalDensity.current
    val colors = AppTheme.colors
    val statusBarTopPx = WindowInsets.statusBars.getTop(density).toFloat()

    LaunchedEffect(isClosing) {
        if (!isClosing) {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 420, easing = EmphasizedDecelerate)
            )
        } else {
            progress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 300, easing = EmphasizedAccelerate)
            )
            onDismissed()
        }
    }

    val isTransitioning by remember {
        derivedStateOf { progress.value < 0.999f }
    }

    val defaultTargetBounds = remember(statusBarTopPx, density) {
        with(density) {
            val left = 16.dp.toPx()
            val avatarPx = 84.dp.toPx()
            val coverHeightPx = 152.dp.toPx()
            val top = statusBarTopPx + coverHeightPx - avatarPx / 2f
            Rect(left, top, left + avatarPx, top + avatarPx)
        }
    }
    val effectiveTarget = targetAvatarBounds?.takeIf { !it.isEmpty } ?: defaultTargetBounds
    val effectiveOrigin = originBounds?.takeIf { !it.isEmpty }
        ?: Rect(center = effectiveTarget.center, radius = effectiveTarget.width * 0.25f)
    val targetWidthPx = effectiveTarget.width.coerceAtLeast(1f)
    val targetSizeDp = with(density) { targetWidthPx.toDp() }
    val startScale = (effectiveOrigin.width / targetWidthPx).coerceIn(0.15f, 2f)

    Box(modifier = Modifier.fillMaxSize()) {
        if (isTransitioning) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val p = progress.value
                        if (p > 0.001f) {
                            drawRect(Color.Black.copy(alpha = 0.14f * p))
                        }
                    }
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = progress.value
                    if (p < 0.999f) {
                        val avatarT = (p * 1.18f).coerceIn(0f, 1f)
                        val cx = lerp(effectiveOrigin.center.x, effectiveTarget.center.x, avatarT)
                        val cy = lerp(effectiveOrigin.center.y, effectiveTarget.center.y, avatarT)
                        val maxDx = max(cx, size.width - cx)
                        val maxDy = max(cy, size.height - cy)
                        val maxRadius = hypot(maxDx, maxDy) + 12f
                        val minRadius = (effectiveOrigin.width * 0.5f).coerceAtLeast(1f)
                        val revealRadius = lerp(minRadius, maxRadius, p)
                        shape = CircularRevealShape(center = Offset(cx, cy), radius = revealRadius)
                        clip = true
                    } else {
                        clip = false
                    }
                }
        ) {
            content(isTransitioning)
        }

        if (isTransitioning) {
            Box(
                modifier = Modifier
                    .size(targetSizeDp)
                    .graphicsLayer {
                        val p = progress.value
                        val avatarT = (p * 1.18f).coerceIn(0f, 1f)
                        val cx = lerp(effectiveOrigin.center.x, effectiveTarget.center.x, avatarT)
                        val cy = lerp(effectiveOrigin.center.y, effectiveTarget.center.y, avatarT)
                        val scale = lerp(startScale, 1f, avatarT)
                        translationX = cx - targetWidthPx / 2f
                        translationY = cy - targetWidthPx / 2f
                        scaleX = scale
                        scaleY = scale
                        alpha = (p * 6f).coerceIn(0f, 1f)
                    }
                    .background(colors.surface, CircleShape)
                    .border(4.dp, colors.surface, CircleShape)
            ) {
                Avatar(
                    url = user.avatarUrl,
                    name = user.screenName,
                    size = targetSizeDp,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
