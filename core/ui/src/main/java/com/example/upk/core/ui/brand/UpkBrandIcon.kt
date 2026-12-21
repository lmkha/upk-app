package com.example.upk.core.ui.brand

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.upk.core.ui.R

val LocalBrandIconVariant = staticCompositionLocalOf { BrandIconVariant.DEFAULT }

@Composable
fun UpkBrandIcon(
    modifier: Modifier = Modifier,
    variant: BrandIconVariant = LocalBrandIconVariant.current,
    size: Dp = 48.dp,
    contentDescription: String? = null,
) {
    Image(
        painter = painterResource(id = variant.toDrawableRes()),
        contentDescription = contentDescription,
        contentScale = ContentScale.Fit,
        modifier = modifier.size(size),
    )
}

@DrawableRes
internal fun BrandIconVariant.toDrawableRes(): Int = when (this) {
    BrandIconVariant.DEFAULT -> R.drawable.ic_brand_logo_default
    BrandIconVariant.CHRISTMAS -> R.drawable.ic_brand_logo_christmas
    BrandIconVariant.LUNAR_NEW_YEAR -> R.drawable.ic_brand_logo_lunar_new_year
    BrandIconVariant.LUNAR_NEW_YEAR_ALT -> R.drawable.ic_brand_logo_lunar_new_year_alt
}

@Preview(showBackground = true, name = "All Brand Icon Variants")
@Composable
private fun UpkBrandIconAllVariantsPreview() {
    MaterialTheme {
        Surface {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(16.dp),
            ) {
                BrandIconVariant.entries.forEach { variant ->
                    UpkBrandIcon(variant = variant)
                }
            }
        }
    }
}
