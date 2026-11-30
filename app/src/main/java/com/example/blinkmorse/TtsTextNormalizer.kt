package com.example.blinkmorse

import java.util.Locale

object TtsTextNormalizer {
    val SPELLED_ACRONYMS: Set<String> = setOf(
        "SOS", "CR", "AC", "TV", "IV", "ICU", "ER", "BP", "ECG", "CPR",
        "MRI", "CT", "ID", "SMS", "ATM", "USB", "PM", "PH",
    )

    val CONTRACTION_MAP: Map<String, String> = mapOf(
        "CANT" to "can't",
        "DONT" to "don't",
        "WONT" to "won't",
        "DIDNT" to "didn't",
        "DOESNT" to "doesn't",
        "ISNT" to "isn't",
        "ARENT" to "aren't",
        "HAVENT" to "haven't",
        "HASNT" to "hasn't",
        "COULDNT" to "couldn't",
        "WOULDNT" to "wouldn't",
        "SHOULDNT" to "shouldn't",
        "IM" to "I'm",
        "IVE" to "I've",
        "YOURE" to "you're",
        "THATS" to "that's",
        "WHATS" to "what's",
        "LETS" to "let's",
        "HES" to "he's",
        "SHES" to "she's",
        "THEYRE" to "they're",
        "OK" to "okay",
    )

    val ENGLISH_VOICE_TAGLISH_PHONETICS: Map<String, String> = mapOf(
        "NG" to "nang",
        "MGA" to "manga",
        "OO" to "oh oh",
    )

    private val wordToken = Regex("[A-Za-z0-9]+(?:'[A-Za-z]+)?")
    private val whitespace = Regex("\\s+")

    fun isFilipinoLocaleTag(languageTag: String): Boolean =
        listOf("fil", "tl").any { prefix ->
            languageTag.equals(prefix, ignoreCase = true) ||
                languageTag.startsWith("$prefix-", ignoreCase = true)
        }

    fun normalizeForSpeech(rawText: String, languageTag: String = "en-US"): String {
        val cleanedText = rawText
            .replace('[', ' ')
            .replace(']', ' ')
            .replace(whitespace, " ")
            .trim()
        if (cleanedText.isEmpty()) return ""

        val isFilipino = isFilipinoLocaleTag(languageTag)
        return wordToken.replace(cleanedText) { match ->
            val token = match.value
            when {
                token.any(Char::isDigit) -> token.lowercase(Locale.ROOT)
                '\'' in token -> normalizeApostropheToken(token)
                else -> {
                    val upper = token.uppercase(Locale.ROOT)
                    when {
                        upper in SPELLED_ACRONYMS -> upper.toCharArray().joinToString(" ")
                        upper in CONTRACTION_MAP -> CONTRACTION_MAP.getValue(upper)
                        !isFilipino && upper in ENGLISH_VOICE_TAGLISH_PHONETICS ->
                            ENGLISH_VOICE_TAGLISH_PHONETICS.getValue(upper)
                        upper == "I" && !isFilipino -> "I"
                        else -> upper.lowercase(Locale.ROOT)
                    }
                }
            }
        }
    }

    private fun normalizeApostropheToken(token: String): String =
        if (token.startsWith("I'", ignoreCase = true)) {
            "I'" + token.substring(2).lowercase(Locale.ROOT)
        } else {
            token.lowercase(Locale.ROOT)
        }
}
