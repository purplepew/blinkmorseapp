package com.example.blinkmorse

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppPreferencesTest {
    @Test
    fun exposesDefaultSettingValues() {
        val appPreferences = AppPreferences.from(InMemorySharedPreferences())

        assertEquals(2500L, appPreferences.characterGapMs)
        assertFalse(appPreferences.showCameraPreview)
        assertFalse(appPreferences.touchInputEnabled)
        assertEquals(TextAssistLanguage.BOTH, appPreferences.textAssistLanguage)
        assertEquals("", appPreferences.savedBoardText)
        assertFalse(appPreferences.savedBoardHasPatientBlink)
    }

    @Test
    fun persistsAllSettingsAcrossInstances() {
        val sharedPreferences = InMemorySharedPreferences()
        val appPreferences = AppPreferences.from(sharedPreferences)
        appPreferences.characterGapMs = 3200L
        appPreferences.showCameraPreview = true
        appPreferences.touchInputEnabled = true
        appPreferences.textAssistLanguage = TextAssistLanguage.FIL
        appPreferences.savedBoardText = "draft"
        appPreferences.savedBoardHasPatientBlink = true

        val restored = AppPreferences.from(sharedPreferences)
        assertEquals(3200L, restored.characterGapMs)
        assertTrue(restored.showCameraPreview)
        assertTrue(restored.touchInputEnabled)
        assertEquals(TextAssistLanguage.FIL, restored.textAssistLanguage)
        assertEquals("draft", restored.savedBoardText)
        assertTrue(restored.savedBoardHasPatientBlink)
    }

    @Test
    fun clearsCalibrationAndOtherEntriesWithoutChangingSettings() {
        val sharedPreferences = InMemorySharedPreferences()
        val appPreferences = AppPreferences.from(sharedPreferences)
        appPreferences.characterGapMs = 3200L
        appPreferences.showCameraPreview = true
        appPreferences.touchInputEnabled = true
        appPreferences.textAssistLanguage = TextAssistLanguage.EN
        appPreferences.savedBoardText = "draft2"
        appPreferences.savedBoardHasPatientBlink = true
        sharedPreferences.edit()
            .putString("shortSamples", "200.0,210.0")
            .putString("longSamples", "600.0,610.0")
            .putString("otherCalibrationData", "discard")
            .apply()

        appPreferences.clearCalibrationPreservingSettings()

        assertEquals(3200L, appPreferences.characterGapMs)
        assertTrue(appPreferences.showCameraPreview)
        assertTrue(appPreferences.touchInputEnabled)
        assertEquals(TextAssistLanguage.EN, appPreferences.textAssistLanguage)
        assertEquals("draft2", appPreferences.savedBoardText)
        assertTrue(appPreferences.savedBoardHasPatientBlink)
        assertFalse(sharedPreferences.contains("shortSamples"))
        assertFalse(sharedPreferences.contains("longSamples"))
        assertFalse(sharedPreferences.contains("otherCalibrationData"))
    }

    private class InMemorySharedPreferences : SharedPreferences {
        private val values = mutableMapOf<String, Any>()

        override fun getAll(): MutableMap<String, *> = values.toMutableMap()

        override fun getString(key: String, defValue: String?): String? =
            values[key] as? String ?: defValue

        override fun getStringSet(
            key: String,
            defValues: MutableSet<String>?,
        ): MutableSet<String>? = values[key] as? MutableSet<String> ?: defValues

        override fun getInt(key: String, defValue: Int): Int = values[key] as? Int ?: defValue

        override fun getLong(key: String, defValue: Long): Long = values[key] as? Long ?: defValue

        override fun getFloat(key: String, defValue: Float): Float =
            values[key] as? Float ?: defValue

        override fun getBoolean(key: String, defValue: Boolean): Boolean =
            values[key] as? Boolean ?: defValue

        override fun contains(key: String): Boolean = key in values

        override fun edit(): SharedPreferences.Editor = InMemoryEditor()

        override fun registerOnSharedPreferenceChangeListener(
            listener: SharedPreferences.OnSharedPreferenceChangeListener,
        ) = Unit

        override fun unregisterOnSharedPreferenceChangeListener(
            listener: SharedPreferences.OnSharedPreferenceChangeListener,
        ) = Unit

        private inner class InMemoryEditor : SharedPreferences.Editor {
            override fun putString(key: String, value: String?): SharedPreferences.Editor = apply {
                if (value == null) values.remove(key) else values[key] = value
            }

            override fun putStringSet(
                key: String,
                values: MutableSet<String>?,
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
