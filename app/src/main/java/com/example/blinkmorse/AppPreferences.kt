package com.example.blinkmorse

import android.content.Context
import android.content.SharedPreferences

class AppPreferences private constructor(
    private val preferences: SharedPreferences,
) {
    var characterGapMs: Long
        get() = preferences.getLong(KEY_CHARACTER_GAP_MS, DEFAULT_CHARACTER_GAP_MS)
        set(value) {
            preferences.edit().putLong(KEY_CHARACTER_GAP_MS, value).apply()
        }

    var showCameraPreview: Boolean
        get() = preferences.getBoolean(KEY_SHOW_CAMERA_PREVIEW, DEFAULT_SHOW_CAMERA_PREVIEW)
        set(value) {
            preferences.edit().putBoolean(KEY_SHOW_CAMERA_PREVIEW, value).apply()
        }

    var touchInputEnabled: Boolean
        get() = preferences.getBoolean(KEY_TOUCH_INPUT_ENABLED, DEFAULT_TOUCH_INPUT_ENABLED)
        set(value) {
            preferences.edit().putBoolean(KEY_TOUCH_INPUT_ENABLED, value).apply()
        }

    var textAssistLanguage: TextAssistLanguage
        get() = TextAssistLanguage.fromStoredValue(
            preferences.getString(KEY_TEXT_ASSIST_LANGUAGE, DEFAULT_TEXT_ASSIST_LANGUAGE.name)
        )
        set(value) {
            preferences.edit().putString(KEY_TEXT_ASSIST_LANGUAGE, value.storedValue).apply()
        }

    var savedBoardText: String
        get() = preferences.getString(KEY_SAVED_BOARD_TEXT, "") ?: ""
        set(value) {
            preferences.edit().putString(KEY_SAVED_BOARD_TEXT, value).apply()
        }

    var savedBoardHasPatientBlink: Boolean
        get() = preferences.getBoolean(KEY_SAVED_BOARD_HAS_PATIENT_BLINK, false)
        set(value) {
            preferences.edit().putBoolean(KEY_SAVED_BOARD_HAS_PATIENT_BLINK, value).apply()
        }

    fun loadCalibration(adaptiveThreshold: AdaptiveThreshold): Boolean =
        adaptiveThreshold.loadFromPreferences(preferences)

    fun saveCalibration(adaptiveThreshold: AdaptiveThreshold) {
        adaptiveThreshold.saveToPreferences(preferences)
    }

    fun resetToCalibratedBaseline(adaptiveThreshold: AdaptiveThreshold) {
        adaptiveThreshold.resetToCalibratedBaseline(preferences)
    }

    fun clearCalibrationPreservingSettings() {
        val settings = preferences.getAll().filterKeys { it in USER_SETTING_KEYS }
        val editor = preferences.edit().clear()
        settings.forEach { (key, value) ->
            when (value) {
                is Boolean -> editor.putBoolean(key, value)
                is Float -> editor.putFloat(key, value)
                is Int -> editor.putInt(key, value)
                is Long -> editor.putLong(key, value)
                is String -> editor.putString(key, value)
                is Set<*> -> editor.putStringSet(key, value.filterIsInstance<String>().toMutableSet())
            }
        }
        editor.apply()
    }

    companion object {
        const val PREFERENCES_FILE_NAME = "blinkmorse_prefs"
        const val KEY_CHARACTER_GAP_MS = "characterGapMs"
        const val KEY_SHOW_CAMERA_PREVIEW = "showCameraPreview"
        const val KEY_TOUCH_INPUT_ENABLED = "touchInputEnabled"
        const val KEY_TEXT_ASSIST_LANGUAGE = "textAssistLanguage"
        const val KEY_SAVED_BOARD_TEXT = "savedBoardText"
        const val KEY_SAVED_BOARD_HAS_PATIENT_BLINK = "savedBoardHasPatientBlink"

        const val DEFAULT_CHARACTER_GAP_MS = 2500L
        const val DEFAULT_SHOW_CAMERA_PREVIEW = false
        const val DEFAULT_TOUCH_INPUT_ENABLED = false
        val DEFAULT_TEXT_ASSIST_LANGUAGE = TextAssistLanguage.BOTH

        private val USER_SETTING_KEYS = setOf(
            KEY_CHARACTER_GAP_MS,
            KEY_SHOW_CAMERA_PREVIEW,
            KEY_TOUCH_INPUT_ENABLED,
            KEY_TEXT_ASSIST_LANGUAGE,
            KEY_SAVED_BOARD_TEXT,
            KEY_SAVED_BOARD_HAS_PATIENT_BLINK,
        )

        fun from(context: Context): AppPreferences =
            AppPreferences(context.getSharedPreferences(PREFERENCES_FILE_NAME, Context.MODE_PRIVATE))

        internal fun from(preferences: SharedPreferences): AppPreferences = AppPreferences(preferences)
    }
}

val TextAssistLanguage.storedValue: String
    get() = name
