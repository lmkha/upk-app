package com.example.upk.appicon.domain.models

enum class AppIconVariant(val remoteValue: String) {
    DEFAULT("default"),
    CHRISTMAS("christmas"),
    NEW_YEAR("new_year");

    companion object {
        fun fromRemoteValue(raw: String?): AppIconVariant {
            val normalized = raw?.trim()?.lowercase() ?: return DEFAULT
            return entries.firstOrNull { it.remoteValue == normalized } ?: DEFAULT
        }
    }
}
