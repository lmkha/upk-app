package com.example.upk.tutorial.data.repository

import com.example.upk.core.analytics.AnalyticsEvent
import com.example.upk.core.analytics.AnalyticsTracker

class FakeAnalyticsTracker : AnalyticsTracker {

    var logEventCallCount = 0
        private set

    var lastLoggedEvent: AnalyticsEvent? = null
        private set

    var logScreenViewCallCount = 0
        private set

    var lastLoggedScreenName: String? = null
        private set

    override fun logEvent(event: AnalyticsEvent) {
        logEventCallCount++
        lastLoggedEvent = event
    }

    override fun logScreenView(screenName: String) {
        logScreenViewCallCount++
        lastLoggedScreenName = screenName
    }
}
