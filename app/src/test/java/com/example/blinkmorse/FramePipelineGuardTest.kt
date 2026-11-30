package com.example.blinkmorse

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FramePipelineGuardTest {
    @Test
    fun frameInFlightGateRejectsOverlapAndReleases() {
        val gate = FrameInFlightGate()

        assertTrue(gate.tryAcquire(100L))
        assertFalse(gate.tryAcquire(200L))
        gate.release()
        assertTrue(gate.tryAcquire(200L))
    }

    @Test
    fun frameInFlightGateRecoversFromStaleFrameWithoutReleasingNewAcquisition() {
        val gate = FrameInFlightGate(staleTimeoutMs = 1000L)

        assertTrue(gate.tryAcquire(100L))
        assertFalse(gate.tryAcquire(1099L))
        assertTrue(gate.tryAcquire(1100L))
        gate.release(100L)
        assertFalse(gate.tryAcquire(1200L))
        gate.release(1100L)
        assertTrue(gate.tryAcquire(1200L))
    }

    @Test
    fun dispatchGuardSkipsIdleOpenEyeFramesAndDispatchesTransitionsAndBlinkEvents() {
        val idle = BlinkDetector.BlinkResult(
            isClosed = false,
            blinkStarted = false,
            blinkEnded = false,
            durationMs = null,
        )
        assertFalse(FrameDispatchGuard.shouldDispatchToMain(true, true, false, idle))

        val faceTransitions: List<Pair<Boolean?, Boolean>> = listOf(
            null to true,
            true to false,
            false to true,
        )
        faceTransitions.forEach { (previous, current) ->
            assertTrue(FrameDispatchGuard.shouldDispatchToMain(previous, current, false, idle))
        }
        assertTrue(
            FrameDispatchGuard.shouldDispatchToMain(
                true,
                true,
                false,
                BlinkDetector.BlinkResult(true, true, false, null, 100L),
            ),
        )
        assertTrue(
            FrameDispatchGuard.shouldDispatchToMain(
                true,
                true,
                true,
                BlinkDetector.BlinkResult(true, false, false, null, 200L),
            ),
        )
        assertTrue(
            FrameDispatchGuard.shouldDispatchToMain(
                true,
                true,
                true,
                BlinkDetector.BlinkResult(false, false, true, 250L),
            ),
        )
        assertTrue(
            FrameDispatchGuard.shouldDispatchToMain(
                true,
                true,
                true,
                BlinkDetector.BlinkResult(false, false, false, null),
            ),
        )
    }

    @Test
    fun earRemainsInvariantWhenEyePointsAreRotatedWithImageDimensions() {
        val points = listOf(
            100f to 200f,
            140f to 190f,
            160f to 190f,
            200f to 200f,
            160f to 210f,
            140f to 210f,
        )
        val width = 640f
        val height = 480f
        val expected = earFor(points, width.toInt(), height.toInt())
        val rotated = listOf(
            points,
            points.map { (x, y) -> (height - y) to x },
            points.map { (x, y) -> (width - x) to (height - y) },
            points.map { (x, y) -> y to (width - x) },
        )
        val dimensions = listOf(
            640 to 480,
            480 to 640,
            640 to 480,
            480 to 640,
        )

        rotated.zip(dimensions).forEach { (rotatedPoints, size) ->
            assertEquals(expected, earFor(rotatedPoints, size.first, size.second), 0.0001f)
        }
    }

    private fun earFor(points: List<Pair<Float, Float>>, width: Int, height: Int): Float {
        val pixels = points.map { (x, y) -> x / width to y / height }
            .flatMap { (x, y) -> listOf(x * width, y * height) }
        return computeEarFromPoints(
            pixels[0], pixels[1],
            pixels[2], pixels[3],
            pixels[4], pixels[5],
            pixels[6], pixels[7],
            pixels[8], pixels[9],
            pixels[10], pixels[11],
        )
    }
}
