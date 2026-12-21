package com.example.upk.appicon.domain.models

enum class AppIconVariant(val remoteValue: String) {
    DEFAULT("default"),
    CHRISTMAS("christmas"),
    NEW_YEAR_GOAT("new_year_goat"),
    NEW_YEAR_SHEEP("new_year_sheep");

    companion object {
        fun fromRemoteValue(raw: String?): AppIconVariant {
            val normalized = raw?.trim()?.lowercase() ?: return DEFAULT
            return entries.firstOrNull { it.remoteValue == normalized } ?: DEFAULT
        }
    }
}
