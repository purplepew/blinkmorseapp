package com.example.blinkmorse

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TypingGuardTest {

    @Test
    fun involuntaryBlinksUnder190msAreIgnoredInWorkspace() {
        val involuntaryDurations = listOf(80L, 120L, 165L, 189L)
        for (duration in involuntaryDurations) {
            assertEquals(
                "Expected $duration ms to be ignored in workspace dead-zone",
                TypingReleaseOutcome.IGNORED_DEAD_ZONE,
                TypingGuard.classifyRelease(durationMs = duration, dashThresholdMs = 350f)
            )
        }
    }

    @Test
    fun releaseClassifiesDeliberateDotsDashesAndOver2000msCancellation() {
        assertEquals(
            TypingReleaseOutcome.ACCEPTED_DOT,
            TypingGuard.classifyRelease(durationMs = 190L, dashThresholdMs = 350f)
        )
        assertEquals(
            TypingReleaseOutcome.ACCEPTED_DOT,
            TypingGuard.classifyRelease(durationMs = 349L, dashThresholdMs = 350f)
        )
        assertEquals(
            TypingReleaseOutcome.ACCEPTED_DASH,
            TypingGuard.classifyRelease(durationMs = 350L, dashThresholdMs = 350f)
        )
        assertEquals(
            TypingReleaseOutcome.ACCEPTED_DASH,
            TypingGuard.classifyRelease(durationMs = 2000L, dashThresholdMs = 350f)
        )
        assertEquals(
            TypingReleaseOutcome.IGNORED_OUT_OF_RANGE,
            TypingGuard.classifyRelease(durationMs = 2001L, dashThresholdMs = 350f)
        )
    }

    @Test
    fun holdStageProgressesThroughDeadZoneDeliberateDashLockAndUndoSingleFire() {
        val threshold = 360f

        // Still inside silent dead-zone
        val (s1, e1) = TypingGuard.evaluateHoldStage(150L, threshold, TypingHoldStage.NONE)
        assertEquals(TypingHoldStage.NONE, s1)
        assertEquals(TypingHoldEvent.NONE, e1)

        // Cleared 190ms dead-zone -> deliberate hold (pauses decoder timeout)
        val (s2, e2) = TypingGuard.evaluateHoldStage(190L, threshold, s1)
        assertEquals(TypingHoldStage.DELIBERATE_HOLD, s2)
        assertEquals(TypingHoldEvent.ENTERED_DELIBERATE_HOLD, e2)

        // Still below dash threshold -> stays in deliberate hold quietly
        val (s3, e3) = TypingGuard.evaluateHoldStage(320L, threshold, s2)
        assertEquals(TypingHoldStage.DELIBERATE_HOLD, s3)
        assertEquals(TypingHoldEvent.NONE, e3)

        // Crosses adaptive dash threshold -> locks dash once
        val (s4, e4) = TypingGuard.evaluateHoldStage(360L, threshold, s3)
        assertEquals(TypingHoldStage.DASH_LOCKED, s4)
        assertEquals(TypingHoldEvent.LOCKED_DASH, e4)

        // Subsequent frames in dash window do not re-fire
        val (s5, e5) = TypingGuard.evaluateHoldStage(900L, threshold, s4)
        assertEquals(TypingHoldStage.DASH_LOCKED, s5)
        assertEquals(TypingHoldEvent.NONE, e5)

        // Crossing >2000ms triggers hands-free undo / cancel once
        val (s6, e6) = TypingGuard.evaluateHoldStage(2001L, threshold, s5)
        assertEquals(TypingHoldStage.UNDO_CANCEL_TRIGGERED, s6)
        assertEquals(TypingHoldEvent.TRIGGER_UNDO_OR_CANCEL, e6)

        // Continuing to rest eyes does not double-trigger undo
        val (s7, e7) = TypingGuard.evaluateHoldStage(2800L, threshold, s6)
        assertEquals(TypingHoldStage.UNDO_CANCEL_TRIGGERED, s7)
        assertEquals(TypingHoldEvent.NONE, e7)
    }

    @Test
    fun holdStageHandlesFrameDropJumpAndNeverLocksDashInsideDeadZone() {
        // Frame jump from NONE straight to 420ms fires LOCKED_DASH immediately
        val (jumpedStage, jumpedEvent) = TypingGuard.evaluateHoldStage(
            holdDurationMs = 420L,
            dashThresholdMs = 350f,
            currentStage = TypingHoldStage.NONE
        )
        assertEquals(TypingHoldStage.DASH_LOCKED, jumpedStage)
        assertEquals(TypingHoldEvent.LOCKED_DASH, jumpedEvent)

        // Even if a legacy threshold were somehow <190ms, dead-zone stays silent
        val (guardedStage, guardedEvent) = TypingGuard.evaluateHoldStage(
            holdDurationMs = 150L,
            dashThresholdMs = 140f,
            currentStage = TypingHoldStage.NONE
        )
        assertEquals(TypingHoldStage.NONE, guardedStage)
        assertEquals(TypingHoldEvent.NONE, guardedEvent)
    }

    @Test
    fun adaptiveThresholdPopLastStagedBlinkUnwindsStagedSamplesInOrder() {
        val adaptive = AdaptiveThreshold()
        repeat(10) { adaptive.seedShortSample(220f) }
        repeat(10) { adaptive.seedLongSample(620f) }
        // shortCenter = 220, longCenter = 620, separation = 400
        // threshold = 220 + 160 = 380; margin = 80 -> lower = 300, upper = 460

        assertFalse(adaptive.popLastStagedBlink())

        assertEquals(".", adaptive.classifyAndAdapt(240L)) // Staged Short
        assertEquals("-", adaptive.classifyAndAdapt(400L)) // Ignored (Margin)
        assertEquals("-", adaptive.classifyAndAdapt(750L)) // Staged Long (outlier we undo)

        // Pop the 750ms staged long blink
        assertTrue(adaptive.popLastStagedBlink())
        // Pop the 400ms margin blink
        assertTrue(adaptive.popLastStagedBlink())

        // Committing should apply only the remaining 240ms short blink, leaving longCenter untouched
        adaptive.commitStagedBlinks()
        assertEquals(620f, adaptive.longCenter, 0.01f)
        assertTrue(adaptive.getShortSamples().last() == 240f)
        assertFalse(adaptive.popLastStagedBlink())
    }
}
