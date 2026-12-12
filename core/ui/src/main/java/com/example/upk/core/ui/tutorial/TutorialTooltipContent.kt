package com.example.upk.core.ui.tutorial

data class TutorialTooltipContent(
    val title: String,
    val description: String,
    val nextLabel: String,
    val closeContentDescription: String = "Close tutorial",
    val touchMode: TutorialTouchMode = TutorialTouchMode.PASS_THROUGH_TARGET,
    val cutoutShape: SpotlightShape = SpotlightShape.RoundedRect(),
    val previousLabel: String? = null,
    val progress: TutorialProgress? = null,
)
