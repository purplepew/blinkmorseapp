package com.example.blinkmorse

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveThresholdCalibrationTest {

    @Test
    fun fiveSamplesPersistLoadUndoAndResetToCalibratedBaseline() {
        val shortSamples = listOf(200f, 210f, 220f, 230f, 240f)
        val longSamples = listOf(600f, 610f, 620f, 630f, 640f)
        val threshold = AdaptiveThreshold()
        shortSamples.forEach(threshold::seedShortSample)
        longSamples.forEach(threshold::seedLongSample)

        assertEquals(CALIBRATION_BLINK_TARGET, threshold.getShortSamples().size)
        assertEquals(CALIBRATION_BLINK_TARGET, threshold.getLongSamples().size)
        assertTrue(threshold.hasValidCalibration())

        val preferences = InMemorySharedPreferences()
        threshold.saveToPreferences(preferences)
        val loadedThreshold = AdaptiveThreshold()
        assertTrue(loadedThreshold.loadFromPreferences(preferences))
        assertEquals(shortSamples, loadedThreshold.getShortSamples())
        assertEquals(longSamples, loadedThreshold.getLongSamples())
        assertEquals(220f, loadedThreshold.shortCenter, 0.01f)
        assertEquals(620f, loadedThreshold.longCenter, 0.01f)

        assertEquals(240f, loadedThreshold.popLastShortSample()!!, 0.01f)
        assertEquals(640f, loadedThreshold.popLastLongSample()!!, 0.01f)
        assertTrue(loadedThreshold.hasValidCalibration())
        assertEquals(4, loadedThreshold.getShortSamples().size)
        assertEquals(4, loadedThreshold.getLongSamples().size)

        loadedThreshold.resetToCalibratedBaseline(preferences)
        assertEquals(shortSamples, loadedThreshold.getShortSamples())
        assertEquals(longSamples, loadedThreshold.getLongSamples())
        assertTrue(loadedThreshold.hasValidCalibration())
    }

    private class InMemorySharedPreferences : SharedPreferences {
        private val values = mutableMapOf<String, Any>()

        override fun getAll(): MutableMap<String, *> = values.toMutableMap()

        override fun getString(key: String, defValue: String?): String? =
            values[key] as? String ?: defValue

        override fun getStringSet(key: String, defValues: MutableSet<String>?): MutableSet<String>? =
            values[key] as? MutableSet<String> ?: defValues

        override fun getInt(key: String, defValue: Int): Int = values[key] as? Int ?: defValue

        override fun getLong(key: String, defValue: Long): Long = values[key] as? Long ?: defValue

        override fun getFloat(key: String, defValue: Float): Float = values[key] as? Float ?: defValue

        override fun getBoolean(key: String, defValue: Boolean): Boolean =
            values[key] as? Boolean ?: defValue

        override fun contains(key: String): Boolean = key in values

        override fun edit(): SharedPreferences.Editor = InMemoryEditor()

        override fun registerOnSharedPreferenceChangeListener(
            listener: SharedPreferences.OnSharedPreferenceChangeListener
        ) = Unit

        override fun unregisterOnSharedPreferenceChangeListener(
            listener: SharedPreferences.OnSharedPreferenceChangeListener
        ) = Unit

        private inner class InMemoryEditor : SharedPreferences.Editor {
            override fun putString(key: String, value: String?): SharedPreferences.Editor = apply {
                if (value == null) values.remove(key) else values[key] = value
            }

            override fun putStringSet(
                key: String,
                values: MutableSet<String>?
            ): SharedPreferences.Editor = apply {
                if (values == null) this@InMemorySharedPreferences.values.remove(key)
                else this@InMemorySharedPreferences.values[key] = values
            }

            override fun putInt(key: String, value: Int): SharedPreferences.Editor = apply {
                values[key] = value
            }

            override fun putLong(key: String, value: Long): SharedPreferences.Editor = apply {
                values[key] = value
            }

            override fun putFloat(key: String, value: Float): SharedPreferences.Editor = apply {
                values[key] = value
            }

            override fun putBoolean(key: String, value: Boolean): SharedPreferences.Editor = apply {
                values[key] = value
            }

            override fun remove(key: String): SharedPreferences.Editor = apply {
                values.remove(key)
            }

            override fun clear(): SharedPreferences.Editor = apply {
                values.clear()
            }

            override fun commit(): Boolean = true

            override fun apply() = Unit
        }
    }
}
