package com.example.upk.tutorial.domain.models

enum class TutorialFlow(
    val key: String,
    val version: Int,
) {
    COLOR_DEMO(
        key = "color_demo",
        version = 1,
    ),
    PLAYER_SANDBOX(
        key = "player_sandbox",
        version = 1,
    ),
    SOUND_EFFECTS(
        key = "sound_effects",
        version = 1,
    ),
}
