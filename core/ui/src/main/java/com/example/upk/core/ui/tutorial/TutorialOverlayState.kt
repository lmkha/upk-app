package com.example.upk.core.ui.tutorial

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Rect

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
