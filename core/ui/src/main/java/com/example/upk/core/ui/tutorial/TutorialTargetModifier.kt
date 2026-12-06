package com.example.upk.core.ui.tutorial

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import com.example.upk.core.domain.tutorial.TutorialTargetKey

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
