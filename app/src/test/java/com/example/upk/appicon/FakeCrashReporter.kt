package com.example.upk.appicon

import com.example.upk.core.crashlytics.CrashReporter

internal class FakeCrashReporter : CrashReporter {

    private val _recordedExceptions = mutableListOf<Throwable>()
    val recordedExceptions: List<Throwable>
        get() = _recordedExceptions.toList()

    private val _logs = mutableListOf<String>()
    val logs: List<String>
        get() = _logs.toList()

    private val _customKeys = mutableMapOf<String, String>()
    val customKeys: Map<String, String>
        get() = _customKeys.toMap()

    override fun recordNonFatal(exception: Throwable) {
        _recordedExceptions.add(exception)
    }

    override fun log(message: String) {
        _logs.add(message)
    }

    override fun setCustomKey(key: String, value: String) {
        _customKeys[key] = value
    }
}
