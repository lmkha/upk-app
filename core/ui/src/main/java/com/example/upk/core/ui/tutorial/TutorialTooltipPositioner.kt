package com.example.upk.core.ui.tutorial

/** Preferred vertical placement for [TutorialTooltipCard] relative to the spotlight target. */
enum class TutorialTooltipPlacement {
    Auto,
    Above,
    Below,
}

internal fun computeTooltipTopPx(
    overlayHeightPx: Int,
    topInsetPx: Int,
    bottomInsetPx: Int,
    tooltipHeightPx: Int,
    spacingPx: Int,
    targetTopPx: Int,
    targetBottomPx: Int,
    placement: TutorialTooltipPlacement = TutorialTooltipPlacement.Auto,
): Int {
    val minTopPx = topInsetPx + spacingPx
    val maxTopPx = (overlayHeightPx - bottomInsetPx - tooltipHeightPx - spacingPx)
        .coerceAtLeast(minTopPx)
    val spaceBelow = overlayHeightPx - bottomInsetPx - targetBottomPx
    val placeAbove = when (placement) {
        TutorialTooltipPlacement.Above -> true
        TutorialTooltipPlacement.Below -> false
        TutorialTooltipPlacement.Auto ->
            tooltipHeightPx > 0 && spaceBelow < tooltipHeightPx + spacingPx * 2
    }
    val rawTopPx = if (placeAbove) {
        targetTopPx - tooltipHeightPx - spacingPx
    } else {
        targetBottomPx + spacingPx
    }
    return rawTopPx.coerceIn(minTopPx, maxTopPx)
}
