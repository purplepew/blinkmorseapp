package com.example.blinkmorse

class AdaptiveThreshold(
    private val windowSize: Int = WINDOW_SIZE,
    private val minimumSeparationMs: Float = MINIMUM_SEPARATION_MS,
    private val adaptationMargin: Float = ADAPTATION_MARGIN,
    private val weightedBoundary: Float = WEIGHTED_BOUNDARY
) {
    companion object {
        const val WINDOW_SIZE = 10
        const val MINIMUM_SEPARATION_MS = 50.0f
        const val ADAPTATION_MARGIN = 0.20f
        const val WEIGHTED_BOUNDARY = 0.40f
    }

    private val shortSamples = mutableListOf<Float>()
    private val longSamples = mutableListOf<Float>()

    private val stagedShorts = mutableListOf<Float>()
    private val stagedLongs = mutableListOf<Float>()
    private val stagedHistory = mutableListOf<String>()

    var shortCenter: Float = 0f
        private set
    var longCenter: Float = 0f
        private set
    var threshold: Float = 0f
        private set

    var lastAdaptation: String = "N/A"
        private set

    fun seedShortSample(duration: Float) {
        shortSamples.add(duration)
        if (shortSamples.size > windowSize) {
            shortSamples.removeAt(0)
        }
        update()
    }

    fun seedLongSample(duration: Float) {
        longSamples.add(duration)
        if (longSamples.size > windowSize) {
            longSamples.removeAt(0)
        }
        update()
    }

    fun popLastShortSample(): Float? {
        if (shortSamples.isEmpty()) return null
        val removed = shortSamples.removeAt(shortSamples.lastIndex)
        recalculateAfterPop()
        return removed
    }

    fun popLastLongSample(): Float? {
        if (longSamples.isEmpty()) return null
        val removed = longSamples.removeAt(longSamples.lastIndex)
        recalculateAfterPop()
        return removed
    }

    fun getShortSamples(): List<Float> = shortSamples.toList()

    fun getLongSamples(): List<Float> = longSamples.toList()

    fun classifyAndAdapt(durationMs: Long): String {
        val duration = durationMs.toFloat()

        // 1. Classification based on current threshold
        val symbol = if (duration < threshold) "." else "-"

        // 2. Gatekeeping check for adaptation using 20% margin
        val separation = longCenter - shortCenter
        val margin = separation * adaptationMargin
        val lowerBoundary = threshold - margin
        val upperBoundary = threshold + margin

        if (duration < lowerBoundary) {
            stagedShorts.add(duration)
            stagedHistory.add(".")
            lastAdaptation = "Staged Short"
        } else if (duration > upperBoundary) {
            stagedLongs.add(duration)
            stagedHistory.add("-")
            lastAdaptation = "Staged Long"
        } else {
            stagedHistory.add("M")
            lastAdaptation = "Ignored (Margin)"
        }

        return symbol
    }

    fun popLastStagedBlink(): Boolean {
        if (stagedHistory.isEmpty()) return false
        when (stagedHistory.removeAt(stagedHistory.lastIndex)) {
            "." -> if (stagedShorts.isNotEmpty()) stagedShorts.removeAt(stagedShorts.lastIndex)
            "-" -> if (stagedLongs.isNotEmpty()) stagedLongs.removeAt(stagedLongs.lastIndex)
        }
        return true
    }

    fun commitStagedBlinks() {
        stagedShorts.forEach { seedShortSample(it) }
        stagedLongs.forEach { seedLongSample(it) }
        clearStagedBlinks()
    }

    fun clearStagedBlinks() {
        stagedShorts.clear()
        stagedLongs.clear()
        stagedHistory.clear()
    }

    private fun update() {
        if (shortSamples.isEmpty() || longSamples.isEmpty()) return

        val newShortCenter = calculateMedian(shortSamples)
        val newLongCenter = calculateMedian(longSamples)
        val separation = newLongCenter - newShortCenter

        if (separation < minimumSeparationMs) return

        shortCenter = newShortCenter
        longCenter = newLongCenter
        threshold = shortCenter + (separation * weightedBoundary)
    }

    private fun recalculateAfterPop() {
        if (shortSamples.isEmpty() || longSamples.isEmpty()) {
            shortCenter = if (shortSamples.isNotEmpty()) calculateMedian(shortSamples) else 0f
            longCenter = if (longSamples.isNotEmpty()) calculateMedian(longSamples) else 0f
            threshold = 0f
            return
        }

        val newShortCenter = calculateMedian(shortSamples)
        val newLongCenter = calculateMedian(longSamples)
        val separation = newLongCenter - newShortCenter

        shortCenter = newShortCenter
        longCenter = newLongCenter
        threshold = if (separation >= minimumSeparationMs) {
            shortCenter + (separation * weightedBoundary)
        } else {
            0f
        }
    }

    private fun calculateMedian(list: List<Float>): Float {
        if (list.isEmpty()) return 0f
        val sorted = list.sorted()
        val size = sorted.size
        return if (size % 2 == 1) {
            sorted[size / 2]
        } else {
            (sorted[size / 2 - 1] + sorted[size / 2]) / 2.0f
        }
    }

    fun hasValidCalibration(): Boolean {
        if (shortSamples.isEmpty() || longSamples.isEmpty()) return false
        val currentShortMedian = calculateMedian(shortSamples)
        val currentLongMedian = calculateMedian(longSamples)
        return (currentLongMedian - currentShortMedian) >= minimumSeparationMs
    }

    fun resetToCalibratedBaseline(prefs: android.content.SharedPreferences) {
        clearStagedBlinks()
        
        // Attempt to load from immutable preferences
        if (!loadFromPreferences(prefs)) {
            // Fallback to static constant if uncalibrated
            shortSamples.clear()
            longSamples.clear()
            
            // Generate dummy samples to achieve the default hardware cutoff
            // shortCenter = 180.0f, longCenter = 605.0f -> separation = 425.0f
            // threshold = 180.0f + (425.0f * 0.40) = 180.0f + 170.0f = 350.0f
            repeat(10) { shortSamples.add(180.0f) }
            repeat(10) { longSamples.add(605.0f) }
            
            update()
        }
    }

    fun reset() {
        shortSamples.clear()
        longSamples.clear()
        clearStagedBlinks()
        shortCenter = 0f
        longCenter = 0f
        threshold = 0f
        lastAdaptation = "N/A"
    }

    fun saveToPreferences(prefs: android.content.SharedPreferences) {
        val shortStr = shortSamples.joinToString(",")
        val longStr = longSamples.joinToString(",")
        prefs.edit()
            .putString("shortSamples", shortStr)
            .putString("longSamples", longStr)
            .apply()
    }

    fun loadFromPreferences(prefs: android.content.SharedPreferences): Boolean {
        val shortStr = prefs.getString("shortSamples", "") ?: ""
        val longStr = prefs.getString("longSamples", "") ?: ""
        
        if (shortStr.isNotEmpty() && longStr.isNotEmpty()) {
            try {
                shortSamples.clear()
                shortSamples.addAll(shortStr.split(",").map { it.toFloat() })
                
                longSamples.clear()
                longSamples.addAll(longStr.split(",").map { it.toFloat() })
                
                update()
                return hasValidCalibration()
            } catch (e: Exception) {
                reset()
                return false
            }
        }
        return false
    }

    fun hasSavedCalibration(prefs: android.content.SharedPreferences): Boolean {
        val shortStr = prefs.getString("shortSamples", "") ?: ""
        val longStr = prefs.getString("longSamples", "") ?: ""
        return shortStr.isNotEmpty() && longStr.isNotEmpty()
    }
}
