package com.example.upk.core.ui.tutorial.state

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalContext
import com.example.upk.core.ui.tutorial.effect.resolveRemainingRevealDurationMs
import com.example.upk.core.ui.tutorial.model.TutorialMotionSpec
import com.example.upk.core.ui.tutorial.model.TutorialTooltipContent
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

@Stable
internal class TutorialOverlayMotionState(
    initialHasCompletedReveal: Boolean,
) {
    var settledBounds by mutableStateOf<Rect?>(null)
    var settledContent by mutableStateOf<TutorialTooltipContent?>(null)
    var isExiting by mutableStateOf(false)
    val revealAnimatable: Animatable<Float, AnimationVector1D> = Animatable(
        if (initialHasCompletedReveal) 1f else 0f,
    )
    val revealProgress: () -> Float = { revealAnimatable.value }
}

@Composable
internal fun rememberTutorialOverlayMotionState(
    stepKey: Any?,
    targetBoundsInWindow: Rect?,
    content: TutorialTooltipContent?,
    motion: TutorialMotionSpec,
    dismissKey: Any?,
    isOverlayMeasured: Boolean = true,
    onDisplayed: () -> Unit,
    onRequestScrollToTarget: ((Any) -> Unit)?,
    onExitAnimationFinished: () -> Unit,
): TutorialOverlayMotionState {
    val currentMotion by rememberUpdatedState(motion)
    val currentOnDisplayed by rememberUpdatedState(onDisplayed)
    val currentOnRequestScrollToTarget by rememberUpdatedState(onRequestScrollToTarget)
    val currentOnExitAnimationFinished by rememberUpdatedState(onExitAnimationFinished)

    val context = LocalContext.current
    val systemReducedMotion = remember(context) { isReducedMotionEnabled(context) }
    val initialReducedMotion = motion.respectReducedMotion && systemReducedMotion
    val initialShouldAnimateReveal = !initialReducedMotion && motion.enterDurationMs > 0
    var hasCompletedInitialReveal by rememberSaveable { mutableStateOf(!initialShouldAnimateReveal) }
    val state = remember { TutorialOverlayMotionState(initialHasCompletedReveal = hasCompletedInitialReveal) }

    LaunchedEffect(stepKey, targetBoundsInWindow, content, dismissKey, isOverlayMeasured) {
        val activeMotion = currentMotion
        val effectiveReducedMotion = activeMotion.respectReducedMotion && systemReducedMotion
        val shouldAnimateReveal = !effectiveReducedMotion && activeMotion.enterDurationMs > 0
        val shouldAnimateExit = !effectiveReducedMotion && activeMotion.exitDurationMs > 0

        if (stepKey == null || content == null) {
            if (state.settledBounds != null) {
                if (shouldAnimateExit) {
                    state.isExiting = true
                    val durationMs = resolveRemainingRevealDurationMs(
                        currentProgress = state.revealAnimatable.value,
                        targetProgress = 0f,
                        fullDurationMs = activeMotion.exitDurationMs,
                    )
                    if (durationMs > 0) {
                        state.revealAnimatable.animateTo(
                            targetValue = 0f,
                            animationSpec = tween(
                                durationMillis = durationMs,
                                easing = activeMotion.exitEasing,
                            ),
                        )
                    } else {
                        state.revealAnimatable.snapTo(0f)
                    }
                } else {
                    state.revealAnimatable.snapTo(0f)
                }
                state.settledBounds = null
                state.settledContent = null
                state.isExiting = false
            }
            currentOnExitAnimationFinished()
            return@LaunchedEffect
        }
        if (targetBoundsInWindow == null) {
            currentOnRequestScrollToTarget?.invoke(stepKey)
            // Keep the scrim and previous tooltip mounted while waiting for the next target.
            return@LaunchedEffect
        }
        if (!isOverlayMeasured) {
            return@LaunchedEffect
        }
        if (state.settledBounds == null && activeMotion.settleDelayMs > 0L) {
            delay(activeMotion.settleDelayMs.milliseconds)
        }
        state.isExiting = false
        state.settledBounds = targetBoundsInWindow
        state.settledContent = content
        currentOnDisplayed()
        if (!hasCompletedInitialReveal || state.revealAnimatable.value < 1f) {
            if (!shouldAnimateReveal || hasCompletedInitialReveal) {
                state.revealAnimatable.snapTo(1f)
                hasCompletedInitialReveal = true
            } else {
                if (state.revealAnimatable.value == 0f) {
                    // Let Compose mount, measure tooltip size, and warm up the offscreen scrim shader
                    // before starting the reveal animation clock.
                    withFrameNanos { }
                    withFrameNanos { }
                }
                val durationMs = resolveRemainingRevealDurationMs(
                    currentProgress = state.revealAnimatable.value,
                    targetProgress = 1f,
                    fullDurationMs = activeMotion.enterDurationMs,
                )
                if (durationMs > 0) {
                    state.revealAnimatable.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = durationMs,
                            easing = activeMotion.enterEasing,
                        ),
                    )
                } else {
                    state.revealAnimatable.snapTo(1f)
                }
                hasCompletedInitialReveal = true
            }
        }
    }

    return state
}

private fun isReducedMotionEnabled(context: Context): Boolean = try {
    Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
    ) == 0f
} catch (_: Exception) {
    false
}
