package com.example.upk.ui.app

import com.example.upk.appicon.domain.models.AppIconVariant
import com.example.upk.core.ui.brand.BrandIconVariant

internal fun AppIconVariant.toBrandIconVariant(): BrandIconVariant = when (this) {
    AppIconVariant.DEFAULT -> BrandIconVariant.DEFAULT
    AppIconVariant.CHRISTMAS -> BrandIconVariant.CHRISTMAS
    AppIconVariant.LUNAR_NEW_YEAR -> BrandIconVariant.LUNAR_NEW_YEAR
    AppIconVariant.LUNAR_NEW_YEAR_ALT -> BrandIconVariant.LUNAR_NEW_YEAR_ALT
}
