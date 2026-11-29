package com.example.blinkmorse

enum class CalibrationHoldStage {
    NONE,
    LONG_LOCKED,
    UNDO_TRIGGERED
}

enum class CalibrationHoldEvent {
    NONE,
    LOCKED_LONG,
    TRIGGER_UNDO
}

enum class CalibrationReleaseOutcome {
    IGNORED_DEAD_ZONE,
    ACCEPTED_SHORT,
    REJECTED_TOO_LONG_FOR_SHORT,
    REJECTED_TOO_SHORT_FOR_LONG,
    ACCEPTED_LONG,
    IGNORED_OUT_OF_RANGE
}

/**
 * Pure calibration timing guard implementing:
 * - 0..189 ms silent dead-zone (involuntary reflex blinks ignored silently)
 * - 190..349 ms deliberate short dot window (confirmed on eye open)
 * - 350..2000 ms deliberate long dash window (locked mid-hold at 350 ms)
 * - >2000 ms hands-free undo hold (cancels current closure and pops last recorded sample)
 */
object CalibrationGuard {
    const val DEAD_ZONE_MS = 190L
    const val LONG_BLINK_THRESHOLD_MS = 350L
    const val UNDO_HOLD_THRESHOLD_MS = BlinkDetector.MAX_BLINK_DURATION_MS

    fun evaluateHoldStage(
        appState: AppState,
        holdDurationMs: Long,
        currentStage: CalibrationHoldStage
    ): Pair<CalibrationHoldStage, CalibrationHoldEvent> {
        if (appState != AppState.CALIBRATING_SHORT && appState != AppState.CALIBRATING_LONG) {
            return CalibrationHoldStage.NONE to CalibrationHoldEvent.NONE
        }

        if (holdDurationMs > UNDO_HOLD_THRESHOLD_MS) {
            return if (currentStage != CalibrationHoldStage.UNDO_TRIGGERED) {
                CalibrationHoldStage.UNDO_TRIGGERED to CalibrationHoldEvent.TRIGGER_UNDO
            } else {
                currentStage to CalibrationHoldEvent.NONE
            }
        }

        if (appState == AppState.CALIBRATING_LONG && holdDurationMs >= LONG_BLINK_THRESHOLD_MS) {
            return if (currentStage == CalibrationHoldStage.NONE) {
                CalibrationHoldStage.LONG_LOCKED to CalibrationHoldEvent.LOCKED_LONG
            } else {
                currentStage to CalibrationHoldEvent.NONE
            }
        }

        return currentStage to CalibrationHoldEvent.NONE
    }

    fun classifyCalibrationRelease(
        appState: AppState,
        durationMs: Long
    ): CalibrationReleaseOutcome {
        if (appState != AppState.CALIBRATING_SHORT && appState != AppState.CALIBRATING_LONG) {
            return CalibrationReleaseOutcome.IGNORED_OUT_OF_RANGE
        }

        if (durationMs > UNDO_HOLD_THRESHOLD_MS) {
            return CalibrationReleaseOutcome.IGNORED_OUT_OF_RANGE
        }

        if (durationMs < DEAD_ZONE_MS) {
            return CalibrationReleaseOutcome.IGNORED_DEAD_ZONE
        }

        return when (appState) {
            AppState.CALIBRATING_SHORT -> {
                if (durationMs < LONG_BLINK_THRESHOLD_MS) {
                    CalibrationReleaseOutcome.ACCEPTED_SHORT
                } else {
                    CalibrationReleaseOutcome.REJECTED_TOO_LONG_FOR_SHORT
                }
            }
            AppState.CALIBRATING_LONG -> {
                if (durationMs >= LONG_BLINK_THRESHOLD_MS) {
                    CalibrationReleaseOutcome.ACCEPTED_LONG
                } else {
                    CalibrationReleaseOutcome.REJECTED_TOO_SHORT_FOR_LONG
                }
            }
            else -> CalibrationReleaseOutcome.IGNORED_OUT_OF_RANGE
        }
    }
}
