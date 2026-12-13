package com.example.upk.core.ui.tutorial

import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import com.example.upk.core.domain.tutorial.TutorialTargetKey
import com.example.upk.core.ui.tutorial.state.LocalTutorialOverlayState

@Composable
fun Modifier.tutorialTarget(
    targetKey: TutorialTargetKey,
    enabled: Boolean = true,
): Modifier {
    val state = LocalTutorialOverlayState.current ?: return this
    if (!enabled) return this

    val bringIntoViewRequester = remember(targetKey) { BringIntoViewRequester() }

    DisposableEffect(state, targetKey, bringIntoViewRequester) {
        state.registerBringIntoViewRequester(targetKey, bringIntoViewRequester)
        onDispose { state.unregister(targetKey) }
    }

    return this
        .bringIntoViewRequester(bringIntoViewRequester)
        .onGloballyPositioned { coordinates ->
            if (coordinates.isAttached) {
                state.register(targetKey, coordinates.boundsInWindow())
            }
        }
}
