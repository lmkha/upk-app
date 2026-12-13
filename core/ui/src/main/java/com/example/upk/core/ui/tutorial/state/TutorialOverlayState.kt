package com.example.upk.core.ui.tutorial.state

import androidx.compose.foundation.relocation.BringIntoViewRequester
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
    private val bringIntoViewRequesters = mutableMapOf<TutorialTargetKey, BringIntoViewRequester>()

    internal fun register(targetKey: TutorialTargetKey, boundsInWindow: Rect) {
        if (boundsInWindow.width > 0f && boundsInWindow.height > 0f) {
            targets[targetKey] = boundsInWindow
        }
    }

    internal fun registerBringIntoViewRequester(
        targetKey: TutorialTargetKey,
        requester: BringIntoViewRequester,
    ) {
        bringIntoViewRequesters[targetKey] = requester
    }

    internal fun unregister(targetKey: TutorialTargetKey) {
        targets.remove(targetKey)
        bringIntoViewRequesters.remove(targetKey)
    }

    fun boundsFor(targetKey: TutorialTargetKey): Rect? = targets[targetKey]

    suspend fun bringIntoView(targetKey: TutorialTargetKey): Boolean {
        val requester = bringIntoViewRequesters[targetKey] ?: return false
        requester.bringIntoView()
        return true
    }
}

@Composable
fun rememberTutorialOverlayState(): TutorialOverlayState = remember { TutorialOverlayState() }

val LocalTutorialOverlayState = staticCompositionLocalOf<TutorialOverlayState?> { null }
