package com.example.upk.core.remoteconfig.firebase

import com.example.upk.core.crashlytics.CrashReporter

internal class FakeCrashReporter : CrashReporter {

    val nonFatalExceptions = mutableListOf<Throwable>()
    val logs = mutableListOf<String>()
    val customKeys = mutableMapOf<String, String>()

    override fun recordNonFatal(exception: Throwable) {
        nonFatalExceptions += exception
    }

    override fun log(message: String) {
        logs += message
    }

    override fun setCustomKey(key: String, value: String) {
        customKeys[key] = value
    }
}
