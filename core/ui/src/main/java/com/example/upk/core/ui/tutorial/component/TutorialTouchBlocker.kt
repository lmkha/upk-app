package com.example.upk.core.ui.tutorial.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import com.example.upk.core.ui.tutorial.model.TutorialTouchMode
import kotlin.math.roundToInt

@Composable
internal fun TutorialTouchBlocker(
    targetRect: Rect,
    touchMode: TutorialTouchMode,
    modifier: Modifier = Modifier,
) {
    if (touchMode == TutorialTouchMode.INTERCEPT_ALL) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .consumeAllPointerEvents(),
        )
        return
    }

    Layout(
        modifier = modifier.fillMaxSize(),
        content = {
            // 0: Top, 1: Bottom, 2: Left, 3: Right
            repeat(4) {
                Box(modifier = Modifier.consumeAllPointerEvents())
            }
        },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight

        val left = targetRect.left.roundToInt().coerceIn(0, width)
        val top = targetRect.top.roundToInt().coerceIn(0, height)
        val right = targetRect.right.roundToInt().coerceIn(left, width)
        val bottom = targetRect.bottom.roundToInt().coerceIn(top, height)

        val topPlaceable = measurables[0].measure(Constraints.fixed(width, top))
        val bottomPlaceable = measurables[1].measure(
            Constraints.fixed(width, (height - bottom).coerceAtLeast(0)),
        )
        val leftPlaceable = measurables[2].measure(
            Constraints.fixed(left, (bottom - top).coerceAtLeast(0)),
        )
        val rightPlaceable = measurables[3].measure(
            Constraints.fixed((width - right).coerceAtLeast(0), (bottom - top).coerceAtLeast(0)),
        )

        layout(width, height) {
            topPlaceable.place(0, 0)
            bottomPlaceable.place(0, bottom)
            leftPlaceable.place(0, top)
            rightPlaceable.place(right, top)
        }
    }
}

private fun Modifier.consumeAllPointerEvents(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent()
            event.changes.forEach { it.consume() }
        }
    }
}
