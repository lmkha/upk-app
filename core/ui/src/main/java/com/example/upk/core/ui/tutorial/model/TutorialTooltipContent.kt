package com.example.upk.core.ui.tutorial.model

import com.example.upk.core.ui.tutorial.effect.TutorialTapHintEffect

data class TutorialTooltipContent(
    val title: String,
    val description: String,
    val nextLabel: String? = null,
    val closeContentDescription: String? = null,
    val touchMode: TutorialTouchMode = TutorialTouchMode.PASS_THROUGH_TARGET,
    val cutoutShape: SpotlightShape = SpotlightShape.RoundedRect(),
    val previousLabel: String? = null,
    val progress: TutorialProgress? = null,
    val isFinalStep: Boolean = false,
    val tapHintOverride: TutorialTapHintEffect? = null,
    val tooltipPlacementOverride: TutorialTooltipPlacement? = null,
)
