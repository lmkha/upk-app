package com.example.upk.tutorial.domain.models

import com.example.upk.core.domain.tutorial.TutorialTargetKey

/**
 * Contract for every tutorial step enum so each step explicitly declares both the [TutorialFlow]
 * it belongs to and the [TutorialTargetKey] it highlights on screen.
 */
interface TutorialStep {
    val flow: TutorialFlow
    val targetKey: TutorialTargetKey
}
