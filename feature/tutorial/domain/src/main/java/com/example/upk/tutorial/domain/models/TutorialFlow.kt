package com.example.upk.tutorial.domain.models

/**
 * Identifies a versioned tutorial flow owned by a feature.
 *
 * Each feature declares its own [TutorialFlow] constants (for example,
 * `SettingsTutorialFlows.Appearance`) so adding a new tutorial never requires
 * modifying `:feature:tutorial:domain`. Bump [version] to re-show the tutorial
 * to users who completed an earlier revision.
 */
data class TutorialFlow(
    val key: String,
    val version: Int,
) {
    init {
        require(key.isNotBlank()) { "TutorialFlow key must not be blank" }
        require(version >= 1) { "TutorialFlow version must be >= 1" }
    }
}
