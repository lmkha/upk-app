package com.example.upk.core.ui.tutorial

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import com.example.upk.core.domain.tutorial.TutorialSessionKey
import com.example.upk.core.domain.tutorial.TutorialSessionSnapshot
import com.example.upk.core.ui.tutorial.model.TutorialProgress

/**
 * Single-source-of-truth controller exposed by a tutorial flow coordinator to a segment screen.
 *
 * `activeStepIndex` is non-null while this segment owns the active cursor and becomes `null` when
 * the segment is exiting so [TutorialSegmentScaffold] can drive the exit animation before signaling
 * `onExitAnimationFinished`.
 */
@Stable
interface TutorialSegmentController {
    val activeStepIndex: Int?
    val progress: TutorialProgress?
    val canGoBack: Boolean
    val isFinalStep: Boolean
    val session: TutorialSessionSnapshot

    fun next()

    fun previous()

    fun skip()

    fun onExitAnimationFinished()

    fun <T : Any> updateSession(
        key: TutorialSessionKey<T>,
        value: T,
    )

    fun clearSession(key: TutorialSessionKey<*>)
}

/**
 * Self-contained tutorial segment descriptor pairing its declared `stepCount` with its composable
 * entry point so flow graphs never duplicate or drift step counts.
 */
interface TutorialSegmentEntry {
    val stepCount: Int

    @Composable
    fun Content(
        controller: TutorialSegmentController,
        modifier: Modifier,
    )
}
