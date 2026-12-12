package com.example.upk.core.domain.tutorial

/**
 * Contract for a step within a feature tutorial segment. Each step declares only the
 * [TutorialTargetKey] it highlights on screen, keeping feature segments decoupled from
 * any specific tutorial flow.
 */
interface TutorialSegmentStep {
    val targetKey: TutorialTargetKey
}
