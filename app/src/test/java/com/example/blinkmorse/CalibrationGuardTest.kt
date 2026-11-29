package com.example.blinkmorse

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalibrationGuardTest {

    @Test
    fun involuntaryBlinksUnder190msAreIgnoredSilentlyInBothCalibrationPhases() {
        val involuntaryDurations = listOf(80L, 110L, 150L, 189L)
        for (duration in involuntaryDurations) {
            assertEquals(
                "Expected $duration ms to be ignored during CALIBRATING_SHORT",
                CalibrationReleaseOutcome.IGNORED_DEAD_ZONE,
                CalibrationGuard.classifyCalibrationRelease(AppState.CALIBRATING_SHORT, duration)
            )
            assertEquals(
                "Expected $duration ms to be ignored during CALIBRATING_LONG",
                CalibrationReleaseOutcome.IGNORED_DEAD_ZONE,
                CalibrationGuard.classifyCalibrationRelease(AppState.CALIBRATING_LONG, duration)
            )
        }
    }

    @Test
    fun shortCalibrationAccepts190To349msAndRejects350To2000ms() {
        assertEquals(
            CalibrationReleaseOutcome.ACCEPTED_SHORT,
            CalibrationGuard.classifyCalibrationRelease(AppState.CALIBRATING_SHORT, 190L)
        )
        assertEquals(
            CalibrationReleaseOutcome.ACCEPTED_SHORT,
            CalibrationGuard.classifyCalibrationRelease(AppState.CALIBRATING_SHORT, 260L)
        )
        assertEquals(
            CalibrationReleaseOutcome.ACCEPTED_SHORT,
            CalibrationGuard.classifyCalibrationRelease(AppState.CALIBRATING_SHORT, 349L)
        )
        assertEquals(
            CalibrationReleaseOutcome.REJECTED_TOO_LONG_FOR_SHORT,
            CalibrationGuard.classifyCalibrationRelease(AppState.CALIBRATING_SHORT, 350L)
        )
        assertEquals(
            CalibrationReleaseOutcome.REJECTED_TOO_LONG_FOR_SHORT,
            CalibrationGuard.classifyCalibrationRelease(AppState.CALIBRATING_SHORT, 2000L)
        )
        assertEquals(
            CalibrationReleaseOutcome.IGNORED_OUT_OF_RANGE,
            CalibrationGuard.classifyCalibrationRelease(AppState.CALIBRATING_SHORT, 2001L)
        )
    }

    @Test
    fun longCalibrationAccepts350To2000msAndRejects190To349ms() {
        assertEquals(
            CalibrationReleaseOutcome.REJECTED_TOO_SHORT_FOR_LONG,
            CalibrationGuard.classifyCalibrationRelease(AppState.CALIBRATING_LONG, 190L)
        )
        assertEquals(
            CalibrationReleaseOutcome.REJECTED_TOO_SHORT_FOR_LONG,
            CalibrationGuard.classifyCalibrationRelease(AppState.CALIBRATING_LONG, 349L)
        )
        assertEquals(
            CalibrationReleaseOutcome.ACCEPTED_LONG,
            CalibrationGuard.classifyCalibrationRelease(AppState.CALIBRATING_LONG, 350L)
        )
        assertEquals(
            CalibrationReleaseOutcome.ACCEPTED_LONG,
            CalibrationGuard.classifyCalibrationRelease(AppState.CALIBRATING_LONG, 800L)
        )
        assertEquals(
            CalibrationReleaseOutcome.ACCEPTED_LONG,
            CalibrationGuard.classifyCalibrationRelease(AppState.CALIBRATING_LONG, 2000L)
        )
        assertEquals(
            CalibrationReleaseOutcome.IGNORED_OUT_OF_RANGE,
            CalibrationGuard.classifyCalibrationRelease(AppState.CALIBRATING_LONG, 2001L)
        )
    }

    @Test
    fun shortPhaseHoldStaysSilentUntilOver2000msThenTriggersUndoOnce() {
        val (stage1, event1) = CalibrationGuard.evaluateHoldStage(
            AppState.CALIBRATING_SHORT,
            holdDurationMs = 500L,
            currentStage = CalibrationHoldStage.NONE
        )
        assertEquals(CalibrationHoldStage.NONE, stage1)
        assertEquals(CalibrationHoldEvent.NONE, event1)

        val (stage2, event2) = CalibrationGuard.evaluateHoldStage(
            AppState.CALIBRATING_SHORT,
            holdDurationMs = 2000L,
            currentStage = stage1
        )
        assertEquals(CalibrationHoldStage.NONE, stage2)
        assertEquals(CalibrationHoldEvent.NONE, event2)

        val (stage3, event3) = CalibrationGuard.evaluateHoldStage(
            AppState.CALIBRATING_SHORT,
            holdDurationMs = 2001L,
            currentStage = stage2
        )
        assertEquals(CalibrationHoldStage.UNDO_TRIGGERED, stage3)
        assertEquals(CalibrationHoldEvent.TRIGGER_UNDO, event3)

        // Subsequent frames while still held must not double-trigger undo
        val (stage4, event4) = CalibrationGuard.evaluateHoldStage(
            AppState.CALIBRATING_SHORT,
            holdDurationMs = 2400L,
            currentStage = stage3
        )
        assertEquals(CalibrationHoldStage.UNDO_TRIGGERED, stage4)
        assertEquals(CalibrationHoldEvent.NONE, event4)
    }

    @Test
    fun longPhaseHoldLocksAt350msThenTransitionsToUndoOver2000ms() {
        val (stage1, event1) = CalibrationGuard.evaluateHoldStage(
            AppState.CALIBRATING_LONG,
            holdDurationMs = 349L,
            currentStage = CalibrationHoldStage.NONE
        )
        assertEquals(CalibrationHoldStage.NONE, stage1)
        assertEquals(CalibrationHoldEvent.NONE, event1)

        val (stage2, event2) = CalibrationGuard.evaluateHoldStage(
            AppState.CALIBRATING_LONG,
            holdDurationMs = 350L,
            currentStage = stage1
        )
        assertEquals(CalibrationHoldStage.LONG_LOCKED, stage2)
        assertEquals(CalibrationHoldEvent.LOCKED_LONG, event2)

        // Holding between 350 and 2000 ms must not re-fire LONG_LOCKED
        val (stage3, event3) = CalibrationGuard.evaluateHoldStage(
            AppState.CALIBRATING_LONG,
            holdDurationMs = 900L,
            currentStage = stage2
        )
        assertEquals(CalibrationHoldStage.LONG_LOCKED, stage3)
        assertEquals(CalibrationHoldEvent.NONE, event3)

        // Holding past 2000 ms transitions to hands-free undo once
        val (stage4, event4) = CalibrationGuard.evaluateHoldStage(
            AppState.CALIBRATING_LONG,
            holdDurationMs = 2050L,
            currentStage = stage3
        )
        assertEquals(CalibrationHoldStage.UNDO_TRIGGERED, stage4)
        assertEquals(CalibrationHoldEvent.TRIGGER_UNDO, event4)
    }

    @Test
    fun blinkDetectorTracksLiveHoldDurationAndDropsOver2000msRelease() {
        val detector = BlinkDetector()

        val openFrame = detector.update(ear = 0.30f, timestampMs = 1000L)
        assertFalse(openFrame.isClosed)
        assertNull(openFrame.currentHoldDurationMs)

        val startFrame = detector.update(ear = 0.15f, timestampMs = 1100L)
        assertTrue(startFrame.isClosed)
        assertTrue(startFrame.blinkStarted)
        assertEquals(0L, startFrame.currentHoldDurationMs)

        val midFrame = detector.update(ear = 0.15f, timestampMs = 1480L)
        assertTrue(midFrame.isClosed)
        assertFalse(midFrame.blinkStarted)
        assertEquals(380L, midFrame.currentHoldDurationMs)

        val undoFrame = detector.update(ear = 0.15f, timestampMs = 3200L)
        assertTrue(undoFrame.isClosed)
        assertEquals(2100L, undoFrame.currentHoldDurationMs)

        // Reopening after >2000 ms must not emit a valid blink
        val releaseFrame = detector.update(ear = 0.30f, timestampMs = 3300L)
        assertFalse(releaseFrame.isClosed)
        assertFalse(releaseFrame.blinkEnded)
        assertNull(releaseFrame.durationMs)
        assertNull(releaseFrame.currentHoldDurationMs)
    }

    @Test
    fun adaptiveThresholdPopLastSamplesUpdatesMediansAndHandlesEmptyLists() {
        val threshold = AdaptiveThreshold()
        assertNull(threshold.popLastShortSample())
        assertNull(threshold.popLastLongSample())

        threshold.seedShortSample(210f)
        threshold.seedShortSample(250f)
        threshold.seedLongSample(500f)
        threshold.seedLongSample(700f)

        assertEquals(230f, threshold.shortCenter, 0.01f)
        assertEquals(600f, threshold.longCenter, 0.01f)
        assertTrue(threshold.threshold > 0f)

        assertEquals(250f, threshold.popLastShortSample()!!, 0.01f)
        assertEquals(listOf(210f), threshold.getShortSamples())
        assertEquals(210f, threshold.shortCenter, 0.01f)

        assertEquals(700f, threshold.popLastLongSample()!!, 0.01f)
        assertEquals(listOf(500f), threshold.getLongSamples())
        assertEquals(500f, threshold.longCenter, 0.01f)

        // Popping the final long sample clears threshold back to 0
        assertEquals(500f, threshold.popLastLongSample()!!, 0.01f)
        assertTrue(threshold.getLongSamples().isEmpty())
        assertEquals(0f, threshold.longCenter, 0.01f)
        assertEquals(0f, threshold.threshold, 0.01f)
    }
}
