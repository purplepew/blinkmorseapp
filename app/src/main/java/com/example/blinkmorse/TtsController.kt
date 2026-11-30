package com.example.blinkmorse

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

class TtsController(
    context: Context,
    initialLanguage: TextAssistLanguage,
) {
    @Volatile
    private var preferredLanguage: TextAssistLanguage = initialLanguage

    @Volatile
    private var isInitialized: Boolean = false

    @Volatile
    private var isShutdown: Boolean = false

    @Volatile
    private var tts: TextToSpeech? = null

    init {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            val currentEngine = tts ?: engine
            if (status == TextToSpeech.SUCCESS && !isShutdown && currentEngine != null) {
                isInitialized = true
                applyTtsLocale(
                    currentEngine,
                    TextCorrector.resolveTtsLanguageTag(preferredLanguage, ""),
                )
                currentEngine.setSpeechRate(0.80f)
                currentEngine.setPitch(0.95f)
            }
        }
        tts = engine
    }

    fun applyPreferredLanguage(language: TextAssistLanguage) {
        preferredLanguage = language
        val currentEngine = tts
        if (isInitialized && !isShutdown && currentEngine != null) {
            applyTtsLocale(
                currentEngine,
                TextCorrector.resolveTtsLanguageTag(language, ""),
            )
        }
    }

    fun speak(
        text: String,
        utteranceId: String,
        textAssistLanguage: TextAssistLanguage,
        forcedLanguageTag: String? = null,
    ) {
        val currentEngine = tts
        if (!isInitialized || isShutdown || currentEngine == null) return
        val requestedTag =
            forcedLanguageTag ?: TextCorrector.resolveTtsLanguageTag(textAssistLanguage, text)
        val effectiveLanguageTag = applyTtsLocale(currentEngine, requestedTag)
        val normalizedText = TtsTextNormalizer.normalizeForSpeech(text, effectiveLanguageTag)
        val textToSpeak = normalizedText.ifBlank { text }
        currentEngine.speak(textToSpeak, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    fun shutdown() {
        isShutdown = true
        isInitialized = false
        val currentEngine = tts
        tts = null
        currentEngine?.stop()
        currentEngine?.shutdown()
    }

    private fun applyTtsLocale(tts: TextToSpeech?, languageTag: String): String {
        if (tts == null) return languageTag
        val result = tts.setLanguage(Locale.forLanguageTag(languageTag))
        if (result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED) {
            return languageTag
        }

        if (languageTag == "fil-PH") {
            val fallbackResult = tts.setLanguage(Locale.forLanguageTag("tl-PH"))
            if (fallbackResult != TextToSpeech.LANG_MISSING_DATA &&
                fallbackResult != TextToSpeech.LANG_NOT_SUPPORTED
            ) return "tl-PH"
        }
        tts.setLanguage(Locale.US)
        return "en-US"
    }
}
