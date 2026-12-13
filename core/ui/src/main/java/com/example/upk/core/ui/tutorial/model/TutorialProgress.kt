package com.example.upk.core.ui.tutorial.model

/**
 * One-based step progress across a tutorial flow (e.g. step 2 of 5).
 */
data class TutorialProgress(
    val currentStep: Int,
    val totalSteps: Int,
) {
    init {
        require(totalSteps >= 1) { "totalSteps must be at least 1, was $totalSteps" }
        require(currentStep in 1..totalSteps) {
            "currentStep must be in 1..$totalSteps, was $currentStep"
        }
    }
}
