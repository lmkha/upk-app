package com.example.upk.core.ui.tutorial

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Rect
import com.example.upk.core.domain.tutorial.TutorialTargetKey

@Stable
class TutorialOverlayState internal constructor() {
    private val targets = mutableStateMapOf<TutorialTargetKey, Rect>()

    internal fun register(targetKey: TutorialTargetKey, boundsInWindow: Rect) {
        if (boundsInWindow.width > 0f && boundsInWindow.height > 0f) {
            targets[targetKey] = boundsInWindow
        }
    }

    internal fun unregister(targetKey: TutorialTargetKey) {
        targets.remove(targetKey)
    }

    fun boundsFor(targetKey: TutorialTargetKey): Rect? = targets[targetKey]
}

@Composable
fun rememberTutorialOverlayState(): TutorialOverlayState = remember { TutorialOverlayState() }

val LocalTutorialOverlayState = staticCompositionLocalOf<TutorialOverlayState?> { null }
