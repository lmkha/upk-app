package com.example.upk.core.domain.tutorial

/**
 * Stable identifier for a tutorial segment inside a flow, matching the owning segment entry and
 * used by segment ViewModels to observe and control their active tutorial slice.
 */
@JvmInline
value class TutorialSegmentId(
    val value: String,
) {
    init {
        require(value.isNotBlank()) { "TutorialSegmentId must not be blank" }
    }
}
