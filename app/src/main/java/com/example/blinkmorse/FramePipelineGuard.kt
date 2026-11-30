package com.example.blinkmorse

import java.util.concurrent.atomic.AtomicBoolean

class FrameInFlightGate(private val staleTimeoutMs: Long = 1000L) {
    private val inFlight = AtomicBoolean(false)
    private var acquiredAtMs: Long? = null

    init {
        require(staleTimeoutMs > 0L)
    }

    @Synchronized
    fun tryAcquire(nowMs: Long): Boolean {
        val acquiredAt = acquiredAtMs
        if (inFlight.get() && (acquiredAt == null || nowMs < acquiredAt ||
                nowMs - acquiredAt < staleTimeoutMs)
        ) {
            return false
        }
        acquiredAtMs = nowMs
        inFlight.set(true)
        return true
    }

    @Synchronized
    fun release() {
        acquiredAtMs = null
        inFlight.set(false)
    }

    @Synchronized
    fun release(acquisitionTimeMs: Long) {
        if (acquiredAtMs == acquisitionTimeMs) release()
    }

    @Synchronized
    fun reset() = release()
}

object FrameDispatchGuard {
    fun shouldDispatchToMain(
        previousFaceDetected: Boolean?,
        currentFaceDetected: Boolean,
        wasClosed: Boolean,
        blinkResult: BlinkDetector.BlinkResult?,
    ): Boolean =
        previousFaceDetected != currentFaceDetected ||
            blinkResult?.let {
                it.isClosed || it.blinkStarted || it.blinkEnded || (wasClosed && !it.isClosed)
            } == true
}
