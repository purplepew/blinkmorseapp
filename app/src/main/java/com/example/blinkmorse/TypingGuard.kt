package com.example.blinkmorse

enum class TypingHoldStage {
    NONE,
    DELIBERATE_HOLD,
    DASH_LOCKED,
    UNDO_CANCEL_TRIGGERED
}

enum class TypingHoldEvent {
    NONE,
    ENTERED_DELIBERATE_HOLD,
    LOCKED_DASH,
    TRIGGER_UNDO_OR_CANCEL
}

enum class TypingReleaseOutcome {
    IGNORED_DEAD_ZONE,
    ACCEPTED_DOT,
    ACCEPTED_DASH,
    IGNORED_OUT_OF_RANGE
}

/**
 * Pure main-workspace timing guard mirroring CalibrationGuard:
 * - 0..189 ms: silent dead-zone (involuntary reflex blinks pass silently)
 * - 190 ms..threshold: deliberate dot window (confirmed on eye open)
 * - threshold..2000 ms: deliberate dash window (locked mid-hold on threshold crossing)
 * - >2000 ms: hands-free undo / cancel hold (pops last buffered symbol or cancels current hold)
 */
object TypingGuard {
    const val DEAD_ZONE_MS = CalibrationGuard.DEAD_ZONE_MS
    const val UNDO_HOLD_THRESHOLD_MS = BlinkDetector.MAX_BLINK_DURATION_MS

    fun evaluateHoldStage(
        holdDurationMs: Long,
        dashThresholdMs: Float,
        currentStage: TypingHoldStage
    ): Pair<TypingHoldStage, TypingHoldEvent> {
        if (holdDurationMs > UNDO_HOLD_THRESHOLD_MS) {
            return if (currentStage != TypingHoldStage.UNDO_CANCEL_TRIGGERED) {
                TypingHoldStage.UNDO_CANCEL_TRIGGERED to TypingHoldEvent.TRIGGER_UNDO_OR_CANCEL
            } else {
                currentStage to TypingHoldEvent.NONE
            }
        }

        val effectiveDashThreshold = maxOf(DEAD_ZONE_MS.toFloat(), dashThresholdMs)
        if (dashThresholdMs > 0f && holdDurationMs.toFloat() >= effectiveDashThreshold) {
            return if (currentStage < TypingHoldStage.DASH_LOCKED) {
                TypingHoldStage.DASH_LOCKED to TypingHoldEvent.LOCKED_DASH
            } else {
                currentStage to TypingHoldEvent.NONE
            }
        }

        if (holdDurationMs >= DEAD_ZONE_MS) {
            return if (currentStage == TypingHoldStage.NONE) {
                TypingHoldStage.DELIBERATE_HOLD to TypingHoldEvent.ENTERED_DELIBERATE_HOLD
            } else {
                currentStage to TypingHoldEvent.NONE
            }
        }

        return currentStage to TypingHoldEvent.NONE
    }

    fun classifyRelease(
        durationMs: Long,
        dashThresholdMs: Float
    ): TypingReleaseOutcome {
        if (durationMs > UNDO_HOLD_THRESHOLD_MS) {
            return TypingReleaseOutcome.IGNORED_OUT_OF_RANGE
        }

        if (durationMs < DEAD_ZONE_MS) {
            return TypingReleaseOutcome.IGNORED_DEAD_ZONE
        }

        return if (dashThresholdMs > 0f && durationMs.toFloat() >= dashThresholdMs) {
            TypingReleaseOutcome.ACCEPTED_DASH
        } else {
            TypingReleaseOutcome.ACCEPTED_DOT
        }
    }
}
