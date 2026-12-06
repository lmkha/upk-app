package com.example.upk.tutorial.domain.models

enum class TutorialFlow(
    val key: String,
    val version: Int,
) {
    PLAYER_SANDBOX(
        key = "player_sandbox",
        version = 1,
    ),
    SOUND_EFFECTS(
        key = "sound_effects",
        version = 1,
    ),
    SETTINGS_APPEARANCE(
        key = "settings_appearance",
        version = 1,
    ),
    HOME_ONBOARDING(
        key = "home_onboarding",
        version = 1,
    ),
}
