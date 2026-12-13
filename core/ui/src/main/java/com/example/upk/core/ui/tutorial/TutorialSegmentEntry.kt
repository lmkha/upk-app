package com.example.upk.core.ui.tutorial

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.upk.core.domain.tutorial.TutorialSegmentId

/**
 * Self-contained tutorial segment descriptor pairing its stable [id] and declared `stepCount`
 * with its composable entry point so flow graphs never duplicate or drift step metadata.
 */
interface TutorialSegmentEntry {
    val id: TutorialSegmentId
    val stepCount: Int

    @Composable
    fun Content(modifier: Modifier)
}
