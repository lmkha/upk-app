package com.example.upk.ui.tutorial

import com.example.upk.core.analytics.AnalyticsEvent
import com.example.upk.core.analytics.AnalyticsTracker

class FakeAnalyticsTracker : AnalyticsTracker {

    var logEventCallCount: Int = 0
        private set

    var lastLoggedEvent: AnalyticsEvent? = null
        private set

    override fun logEvent(event: AnalyticsEvent) {
        logEventCallCount++
        lastLoggedEvent = event
    }

    override fun logScreenView(screenName: String) = Unit
}
