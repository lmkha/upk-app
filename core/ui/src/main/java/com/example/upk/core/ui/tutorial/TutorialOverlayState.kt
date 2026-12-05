package com.example.upk.core.ui.tutorial

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned

@Stable
class TutorialOverlayState {
    val targets: Map<TutorialTargetKey, Rect>
        field = mutableStateMapOf<TutorialTargetKey, Rect>()

    fun register(targetKey: TutorialTargetKey, boundsInWindow: Rect) {
        if (boundsInWindow.width > 0f && boundsInWindow.height > 0f) {
            targets[targetKey] = boundsInWindow
        }
    }

    fun unregister(targetKey: TutorialTargetKey) {
        targets.remove(targetKey)
    }

    fun boundsFor(targetKey: TutorialTargetKey): Rect? = targets[targetKey]
}

@Composable
fun rememberTutorialOverlayState(): TutorialOverlayState = remember { TutorialOverlayState() }

val LocalTutorialOverlayState = staticCompositionLocalOf<TutorialOverlayState?> { null }

@Composable
fun Modifier.tutorialTarget(
    targetKey: TutorialTargetKey,
    enabled: Boolean = true,
): Modifier {
    val state = LocalTutorialOverlayState.current ?: return this
    if (!enabled) return this

    DisposableEffect(state, targetKey) {
        onDispose { state.unregister(targetKey) }
    }

    return this.onGloballyPositioned { coordinates ->
        if (coordinates.isAttached) {
            state.register(targetKey, coordinates.boundsInWindow())
        }
    }
}
