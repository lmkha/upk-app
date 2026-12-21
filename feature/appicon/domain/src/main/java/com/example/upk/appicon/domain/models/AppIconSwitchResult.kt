package com.example.upk.appicon.domain.models

data class AppIconSwitchResult(
    val previousVariant: AppIconVariant,
    val activeVariant: AppIconVariant,
    val changed: Boolean,
)
