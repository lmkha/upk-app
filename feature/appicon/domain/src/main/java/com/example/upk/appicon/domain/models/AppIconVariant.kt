package com.example.upk.appicon.domain.models

enum class AppIconVariant(val remoteValue: String) {
    DEFAULT("default"),
    CHRISTMAS("christmas"),
    LUNAR_NEW_YEAR("lunar_new_year"),
    LUNAR_NEW_YEAR_ALT("lunar_new_year_alt");

    companion object {
        fun fromRemoteValue(raw: String?): AppIconVariant {
            val normalized = raw?.trim()?.lowercase() ?: return DEFAULT
            return entries.firstOrNull { it.remoteValue == normalized } ?: DEFAULT
        }
    }
}
