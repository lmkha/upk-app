package com.example.upk.core.ui.tutorial.model

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

sealed interface SpotlightShape {
    data class RoundedRect(val cornerRadius: Dp = 12.dp) : SpotlightShape
    data object Circle : SpotlightShape
}
