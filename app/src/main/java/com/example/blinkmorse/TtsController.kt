package com.example.blinkmorse

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

class TtsController(
    context: Context,
    initialLanguage: TextAssistLanguage,
) {
    private var preferredLanguage = initialLanguage
    private var tts: TextToSpeech? = TextToSpeech(context) { status ->
        if (status == TextToSpeech.SUCCESS) {
            tts?.let { speech ->
                applyPreferredLanguage(preferredLanguage)
                speech.setSpeechRate(0.80f)
                speech.setPitch(0.95f)
            }
        }
    }

    fun applyPreferredLanguage(language: TextAssistLanguage) {
        preferredLanguage = language
        applyTtsLocale(tts, TextCorrector.resolveTtsLanguageTag(language, ""))
    }

    fun speak(
        text: String,
        utteranceId: String,
        textAssistLanguage: TextAssistLanguage,
        forcedLanguageTag: String? = null,
    ) {
        val requestedTag =
            forcedLanguageTag ?: TextCorrector.resolveTtsLanguageTag(textAssistLanguage, text)
        val effectiveLanguageTag = applyTtsLocale(tts, requestedTag)
        val normalizedText = TtsTextNormalizer.normalizeForSpeech(text, effectiveLanguageTag)
        val textToSpeak = normalizedText.ifBlank { text }
        tts?.speak(textToSpeak, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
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
