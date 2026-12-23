@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.example.wealthtracker.ui.motion

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntOffset
import androidx.navigation.NavBackStackEntry
import com.example.wealthtracker.util.FormatUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Motion system: one set of curves and timings, shared elements that carry
 * the same thing (logo, total amount) from screen to screen, numbers that
 * count to their value, and rows that settle in. Everything degrades to a
 * plain layout when the scopes aren't provided (previews, screenshot tests).
 */
object Motion {
    /** Material "emphasized decelerate": quick start, long soft landing. */
    val Emphasized = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    const val SCREEN_MS = 420
    const val SHORT_MS = 220

    val gentleSpring = spring<IntOffset>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)

    // Navigation: the next screen drifts in a little and fades up, the old one
    // drifts the other way and fades out, so it reads as one moving surface.
    val enter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        fadeIn(tween(SCREEN_MS, delayMillis = 60, easing = Emphasized)) +
            slideInHorizontally(tween(SCREEN_MS, easing = Emphasized)) { it / 6 }
    }
    val exit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        fadeOut(tween(SHORT_MS)) + slideOutHorizontally(tween(SCREEN_MS, easing = Emphasized)) { -it / 10 }
    }
    val popEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        fadeIn(tween(SCREEN_MS, delayMillis = 60, easing = Emphasized)) +
            slideInHorizontally(tween(SCREEN_MS, easing = Emphasized)) { -it / 6 }
    }
    val popExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        fadeOut(tween(SHORT_MS)) + slideOutHorizontally(tween(SCREEN_MS, easing = Emphasized)) { it / 10 }
    }

    /** Splash → sign-in → app: soft crossfade with a hint of depth. */
    fun phaseEnter(): EnterTransition =
        fadeIn(tween(500, delayMillis = 80, easing = Emphasized)) + scaleIn(tween(500, easing = Emphasized), initialScale = 0.96f)

    fun phaseExit(): ExitTransition =
        fadeOut(tween(260)) + scaleOut(tween(400, easing = FastOutSlowInEasing), targetScale = 1.03f)
}

val LocalSharedScope = compositionLocalOf<SharedTransitionScope?> { null }
val LocalAnimatedScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/** Shared element keys used across screens. */
object SharedKeys {
    const val BRAND = "brand-title"
    const val TOTAL = "total-amount"
}

/**
 * Lets the same element (e.g. the total amount) travel and resize between
 * two screens instead of disappearing and reappearing. No-op without scopes.
 */
@Composable
fun Modifier.shared(key: String): Modifier {
    val shared = LocalSharedScope.current ?: return this
    val animated = LocalAnimatedScope.current ?: return this
    return with(shared) {
        this@shared.sharedBounds(
            sharedContentState = rememberSharedContentState(key),
            animatedVisibilityScope = animated,
            enter = fadeIn(tween(Motion.SHORT_MS)),
            exit = fadeOut(tween(Motion.SHORT_MS)),
            resizeMode = SharedTransitionScope.ResizeMode.ScaleToBounds()
        )
    }
}

/**
 * Rows/cards rise and fade in once, one after another, the first time they
 * appear. Scrolling back doesn't replay it.
 */
@Composable
fun Modifier.enterStaggered(index: Int, key: Any = index): Modifier {
    var played by rememberSaveable(key) { androidx.compose.runtime.mutableStateOf(false) }
    val alpha = remember(key) { Animatable(if (played) 1f else 0f) }
    val offset = remember(key) { Animatable(if (played) 0f else 28f) }
    LaunchedEffect(key) {
        if (played) return@LaunchedEffect
        delay(40L * index.coerceAtMost(10))
        launch { alpha.animateTo(1f, tween(360, easing = Motion.Emphasized)) }
        offset.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessLow))
        played = true
    }
    return graphicsLayer {
        this.alpha = alpha.value
        translationY = offset.value * density
    }
}

/**
 * An amount in ₹ that counts from its previous value to the new one, so a
 * total feels like it's moving with your data rather than jumping.
 */
@Composable
fun AnimatedAmount(
    value: Double,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    durationMs: Int = 900
) {
    var from by remember { mutableDoubleStateOf(0.0) }
    val progress = remember { Animatable(0f) }
    var target by remember { mutableDoubleStateOf(value) }
    LaunchedEffect(value) {
        // Start from whatever is on screen now: 0 the first time, the old
        // total after a change, or the in-between value if still counting.
        from += (target - from) * progress.value
        target = value
        progress.snapTo(0f)
        progress.animateTo(1f, tween(durationMs, easing = Motion.Emphasized))
    }
    val shown = if (progress.value >= 1f) value else from + (target - from) * progress.value
    // Whole rupees while moving, exact value when it lands
    Text(
        FormatUtils.formatINR(if (progress.value >= 1f) shown else Math.round(shown).toDouble()),
        style = style,
        color = color,
        modifier = modifier,
        maxLines = 1
    )
}
