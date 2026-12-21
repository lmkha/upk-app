package com.example.upk.core.analytics

sealed interface AppAnalyticsEvent : AnalyticsEvent {
    data class ThemeChanged(
        val theme: String
    ) : AppAnalyticsEvent {
        override val name: String = "theme_changed"
        override val params: Map<String, Any> = mapOf(
            "theme" to theme
        )
    }

    data object LogoutClicked : AppAnalyticsEvent {
        override val name: String = "logout_clicked"
    }

    data class TutorialCompleted(
        val flowKey: String,
    ) : AppAnalyticsEvent {
        override val name: String = "tutorial_completed"
        override val params: Map<String, Any> = mapOf(
            "flow_key" to flowKey,
        )
    }

    /**
     * Logged when a user skips a tutorial flow. [stepIndex] is the 1-based global step number.
     */
    data class TutorialSkipped(
        val flowKey: String,
        val stepIndex: Int,
    ) : AppAnalyticsEvent {
        override val name: String = "tutorial_skipped"
        override val params: Map<String, Any> = mapOf(
            "flow_key" to flowKey,
            "step_index" to stepIndex,
        )
    }

    data class AppIconChanged(
        val fromVariant: String,
        val toVariant: String,
    ) : AppAnalyticsEvent {
        override val name: String = "app_icon_changed"
        override val params: Map<String, Any> = mapOf(
            "from_variant" to fromVariant,
            "to_variant" to toVariant,
        )
    }
}