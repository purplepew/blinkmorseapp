package com.example.blinkmorse

import java.util.Locale
import kotlin.math.abs

enum class CorrectionKind { SHORTCUT, FUZZY }

data class AppliedCorrection(
    val originalToken: String,
    val correctedToken: String,
    val appendedSpace: Boolean,
    val resultingLength: Int,
    val kind: CorrectionKind,
)

data class TextCorrectionResult(
    val updatedText: String,
    val appliedCorrection: AppliedCorrection?,
)

object TextCorrector {
    private val TRAILING_ALPHA_TOKEN_REGEX = Regex("(?:^|\\s)([A-Za-z]+)$")
    private val WORD_TOKEN_REGEX = Regex("[A-Za-z]+")

    private val morseCodes = ('A'..'Z').associateWith { letter ->
        MorseDecoder.MORSE_MAP.entries.first { it.value == letter.toString() }.key
    }

    private val morseNeighbors: Set<Pair<Char, Char>> = buildSet {
        morseCodes.forEach { (first, firstCode) ->
            morseCodes.forEach { (second, secondCode) ->
                if (first < second && levenshtein(firstCode, secondCode) == 1) {
                    add(first to second)
                }
            }
        }
    }

    fun processOnSpace(currentText: String, language: TextAssistLanguage): TextCorrectionResult =
        process(currentText, language, appendSpace = true)

    fun processTrailingWord(currentText: String, language: TextAssistLanguage): TextCorrectionResult =
        process(currentText, language, appendSpace = false)

    private fun process(
        currentText: String,
        language: TextAssistLanguage,
        appendSpace: Boolean,
    ): TextCorrectionResult {
        if (language == TextAssistLanguage.OFF) {
            return TextCorrectionResult(currentText + if (appendSpace) " " else "", null)
        }
        val tokenMatch = TRAILING_ALPHA_TOKEN_REGEX.find(currentText)
        val token = tokenMatch?.groupValues?.get(1) ?: return TextCorrectionResult(
            currentText + if (appendSpace) " " else "",
            null,
        )
        val uppercase = token.uppercase(Locale.ROOT)
        if (uppercase in ShortcutDictionary.protectedWords || isValidWord(uppercase, language)) {
            return TextCorrectionResult(currentText + if (appendSpace) " " else "", null)
        }

        val shortcut = ShortcutDictionary.byShortcut[uppercase]
            ?.takeIf { language.includes(it.language) }
        val match = shortcut?.let { it.expansion to CorrectionKind.SHORTCUT }
            ?: fuzzyCorrection(uppercase, language)?.let { it to CorrectionKind.FUZZY }
        if (match == null) {
            return TextCorrectionResult(currentText + if (appendSpace) " " else "", null)
        }

        val corrected = match.first
        val prefix = currentText.dropLast(token.length)
        val space = if (appendSpace) " " else ""
        val updated = "$prefix$corrected$space"
        return TextCorrectionResult(
            updated,
            AppliedCorrection(token, corrected, appendSpace, updated.length, match.second),
        )
    }

    fun revertLastCorrection(
        currentText: String,
        lastCorrection: AppliedCorrection?,
    ): Pair<String, Boolean> {
        if (lastCorrection == null || currentText.length != lastCorrection.resultingLength) {
            return currentText to false
        }
        val correctedSuffix = lastCorrection.correctedToken +
            if (lastCorrection.appendedSpace) " " else ""
        if (!currentText.endsWith(correctedSuffix)) return currentText to false
        return currentText.dropLast(correctedSuffix.length) +
            lastCorrection.originalToken to true
    }

    fun resolveTtsLanguageTag(language: TextAssistLanguage, spokenText: String): String {
        if (language == TextAssistLanguage.EN || language == TextAssistLanguage.OFF) return "en-US"
        if (language == TextAssistLanguage.FIL) return "fil-PH"

        var filipino = 0
        var english = 0
        WORD_TOKEN_REGEX.findAll(spokenText).forEach { match ->
            val word = match.value.uppercase(Locale.ROOT)
            val inFilipino = word in ShortcutDictionary.FIL_WORDS
            val inEnglish = word in ShortcutDictionary.EN_WORDS
            if (inFilipino && !inEnglish) filipino++
            if (inEnglish && !inFilipino) english++
        }
        return if (filipino > english) "fil-PH" else "en-US"
    }

    private fun isValidWord(word: String, language: TextAssistLanguage): Boolean =
        when (language) {
            TextAssistLanguage.OFF -> true
            TextAssistLanguage.EN -> word in ShortcutDictionary.EN_WORDS
            TextAssistLanguage.FIL -> word in ShortcutDictionary.FIL_WORDS
            TextAssistLanguage.BOTH ->
                word in ShortcutDictionary.EN_WORDS || word in ShortcutDictionary.FIL_WORDS
        }

    private fun fuzzyCorrection(token: String, language: TextAssistLanguage): String? {
        if (token.length < 3 || !token.all(Char::isLetter)) return null
        val maxCost = when (token.length) {
            3 -> 0.6
            in 4..5 -> 1.0
            else -> 1.6
        }
        val candidates = candidatesFor(language)
            .asSequence()
            .filter { it.length >= 3 && it != token }
            .map { it to weightedDamerauLevenshtein(token, it) }
            .filter { it.second <= maxCost }
            .sortedBy { it.second }
            .toList()
        val best = candidates.firstOrNull() ?: return null
        if (candidates.drop(1).firstOrNull()?.let { abs(it.second - best.second) < 0.0001 } == true) {
            return null
        }
        return best.first
    }

    private fun candidatesFor(language: TextAssistLanguage): Set<String> = when (language) {
        TextAssistLanguage.OFF -> emptySet()
        TextAssistLanguage.EN -> ShortcutDictionary.EN_WORDS
        TextAssistLanguage.FIL -> ShortcutDictionary.FIL_WORDS
        TextAssistLanguage.BOTH ->
            ShortcutDictionary.EN_WORDS + ShortcutDictionary.FIL_WORDS
    }

    private fun weightedDamerauLevenshtein(first: String, second: String): Double {
        val maxDistance = first.length + second.length
        val distance = Array(first.length + 2) { DoubleArray(second.length + 2) }
        distance[0][0] = maxDistance.toDouble()
        for (i in 0..first.length) {
            distance[i + 1][0] = maxDistance.toDouble()
            distance[i + 1][1] = i.toDouble()
        }
        for (j in 0..second.length) {
            distance[0][j + 1] = maxDistance.toDouble()
            distance[1][j + 1] = j.toDouble()
        }
        val lastRowForCharacter = mutableMapOf<Char, Int>()
        for (i in 1..first.length) {
            var lastMatchingColumn = 0
            for (j in 1..second.length) {
                val previousRow = lastRowForCharacter[second[j - 1]] ?: 0
                val previousColumn = lastMatchingColumn
                val substitution = when {
                    first[i - 1] == second[j - 1] -> 0.0
                    isMorseNeighbor(first[i - 1], second[j - 1]) -> 0.6
                    else -> 1.2
                }
                if (substitution == 0.0) lastMatchingColumn = j
                distance[i + 1][j + 1] = minOf(
                    distance[i][j] + substitution,
                    distance[i + 1][j] + 1.0,
                    distance[i][j + 1] + 1.0,
                    distance[previousRow][previousColumn] +
                        (i - previousRow - 1) + 1.0 + (j - previousColumn - 1),
                )
            }
            lastRowForCharacter[first[i - 1]] = i
        }
        return distance[first.length + 1][second.length + 1]
    }

    private fun isMorseNeighbor(first: Char, second: Char): Boolean {
        if (first == second) return false
        val pair = if (first < second) first to second else second to first
        return pair in morseNeighbors
    }

    private fun levenshtein(first: String, second: String): Int {
        val distance = Array(first.length + 1) { IntArray(second.length + 1) }
        for (i in 0..first.length) distance[i][0] = i
        for (j in 0..second.length) distance[0][j] = j
        for (i in 1..first.length) {
            for (j in 1..second.length) {
                distance[i][j] = minOf(
                    distance[i - 1][j] + 1,
                    distance[i][j - 1] + 1,
                    distance[i - 1][j - 1] + if (first[i - 1] == second[j - 1]) 0 else 1,
                )
            }
        }
        return distance[first.length][second.length]
    }

    private fun TextAssistLanguage.includes(language: ShortcutLanguage): Boolean =
        this == TextAssistLanguage.BOTH ||
            (this == TextAssistLanguage.EN && language == ShortcutLanguage.EN) ||
            (this == TextAssistLanguage.FIL && language == ShortcutLanguage.FIL)
}
