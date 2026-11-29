package com.example.blinkmorse

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TextCorrectorTest {
    @Test
    fun expandsEnglishShortcutsWordByWord() {
        assertEquals("NEED WATER ", typeWords("ND WTR", TextAssistLanguage.BOTH))
        assertEquals("PLEASE HELP ", typeWords("PLS HLP", TextAssistLanguage.EN))
        assertEquals("THANK YOU ", TextCorrector.processOnSpace("THX", TextAssistLanguage.EN).updatedText)
    }

    @Test
    fun expandsFilipinoAndTaglishShortcuts() {
        assertEquals("TUBIG ", TextCorrector.processOnSpace("TBG", TextAssistLanguage.FIL).updatedText)
        assertEquals("SAKIT ", TextCorrector.processOnSpace("SKT", TextAssistLanguage.FIL).updatedText)
        assertEquals("SALAMAT ", TextCorrector.processOnSpace("SLMT", TextAssistLanguage.FIL).updatedText)
        assertEquals("KAILANGAN TUBIG ", typeWords("KLNGN TBG", TextAssistLanguage.BOTH))
        assertEquals("NEED TUBIG ", typeWords("ND TBG", TextAssistLanguage.BOTH))
        assertEquals("SAKIT HEAD ", typeWords("SKT HD", TextAssistLanguage.BOTH))
        assertEquals("PLEASE GAMOT ", typeWords("PLS GMT", TextAssistLanguage.BOTH))
    }

    @Test
    fun filtersLanguagesAndOffMode() {
        assertEquals("TBG ", TextCorrector.processOnSpace("TBG", TextAssistLanguage.EN).updatedText)
        assertEquals("WTR ", TextCorrector.processOnSpace("WTR", TextAssistLanguage.FIL).updatedText)
        assertEquals("ND ", TextCorrector.processOnSpace("ND", TextAssistLanguage.OFF).updatedText)
    }

    @Test
    fun correctsFuzzyTypos() {
        assertEquals("WATER ", TextCorrector.processOnSpace("WATR", TextAssistLanguage.EN).updatedText)
        assertEquals("HELP ", TextCorrector.processOnSpace("HALP", TextAssistLanguage.EN).updatedText)
        assertEquals("TUBIG ", TextCorrector.processOnSpace("TUBG", TextAssistLanguage.FIL).updatedText)
        assertEquals("SAKIT ", TextCorrector.processOnSpace("SAKT", TextAssistLanguage.FIL).updatedText)
    }

    @Test
    fun protectsCommonWordsAndNames() {
        listOf("PO", "KO", "MO", "NA", "PA", "SA", "NG", "OO", "NO", "OK", "SOS", "ULO", "MATA")
            .forEach { token ->
                assertEquals("$token ", TextCorrector.processOnSpace(token, TextAssistLanguage.BOTH).updatedText)
            }
    }

    @Test
    fun preservesValidEverydayWordsAndMixedAlphanumericTokens() {
        listOf(
            "HURTS", "BAKIT", "HOME", "HOLD", "LATE", "KAYA", "SABI", "KANIN", "DALA",
            "ROY", "ANA", "BEN", "2ND", "ROOM2ND",
        ).forEach { token ->
            assertEquals("$token ", TextCorrector.processOnSpace(token, TextAssistLanguage.BOTH).updatedText)
        }
        assertFalse("ROY" in PROTECTED_WORDS)
        assertFalse("ANA" in PROTECTED_WORDS)
        assertFalse("BEN" in PROTECTED_WORDS)
    }

    @Test
    fun dictionaryKeysAreUniqueAndUnprotected() {
        assertEquals(ShortcutDictionary.entries.size, ShortcutDictionary.entries.map { it.shortcut }.toSet().size)
        assertTrue(ShortcutDictionary.entries.none { it.shortcut in ShortcutDictionary.protectedWords })
        assertTrue(ShortcutDictionary.entries.none { it.shortcut == it.expansion })
        assertTrue(ShortcutDictionary.entries.count { it.language == ShortcutLanguage.EN } >= 50)
        assertTrue(ShortcutDictionary.entries.count { it.language == ShortcutLanguage.FIL } >= 50)
        ShortcutDictionary.entries.forEach { entry ->
            entry.expansion.split(' ').forEach { word ->
                val vocabulary = if (entry.language == ShortcutLanguage.EN) EN_WORDS else FIL_WORDS
                assertTrue("$word from ${entry.shortcut} missing from $vocabulary", word in vocabulary)
            }
        }
        assertEquals("ITCHY ", TextCorrector.processOnSpace("ITCH", TextAssistLanguage.EN).updatedText)
    }

    @Test
    fun expandsTrailingWordBeforeSpeakAndSupportsSmartRevert() {
        val result = TextCorrector.processTrailingWord("NEED WTR", TextAssistLanguage.BOTH)
        assertEquals("NEED WATER", result.updatedText)
        assertNotNull(result.appliedCorrection)
        assertEquals("NEED", TextCorrector.processTrailingWord("ND", TextAssistLanguage.BOTH).updatedText)

        val spaced = TextCorrector.processOnSpace("ND", TextAssistLanguage.BOTH)
        assertEquals("NEED ", spaced.updatedText)
        val (reverted, didRevert) = TextCorrector.revertLastCorrection(
            spaced.updatedText,
            spaced.appliedCorrection,
        )
        assertTrue(didRevert)
        assertEquals("ND", reverted)
        assertEquals("N", reverted.dropLast(1))
    }

    @Test
    fun staleCorrectionDoesNotRevertAndFurtherTypingInvalidatesIt() {
        val result = TextCorrector.processOnSpace("ND", TextAssistLanguage.BOTH)
        val changed = result.updatedText + "X"
        val (unchanged, didRevert) = TextCorrector.revertLastCorrection(changed, result.appliedCorrection)
        assertFalse(didRevert)
        assertEquals(changed, unchanged)
    }

    @Test
    fun resolvesTtsLocaleFromSelectedLanguageAndPhrase() {
        assertEquals("en-US", TextCorrector.resolveTtsLanguageTag(TextAssistLanguage.EN, "tubig"))
        assertEquals("en-US", TextCorrector.resolveTtsLanguageTag(TextAssistLanguage.OFF, "tubig"))
        assertEquals("fil-PH", TextCorrector.resolveTtsLanguageTag(TextAssistLanguage.FIL, "water"))
        assertEquals("fil-PH", TextCorrector.resolveTtsLanguageTag(TextAssistLanguage.BOTH, "KAILANGAN TUBIG"))
        assertEquals("fil-PH", TextCorrector.resolveTtsLanguageTag(TextAssistLanguage.BOTH, "ATE UPO NA"))
        assertEquals("en-US", TextCorrector.resolveTtsLanguageTag(TextAssistLanguage.BOTH, "I NEED WATER"))
    }

    @Test
    fun usesMorseNeighborSubstitutionForFuzzyMatching() {
        assertEquals("AKO ", TextCorrector.processOnSpace("EKO", TextAssistLanguage.FIL).updatedText)
    }

    @Test
    fun invalidLanguagePreferenceDefaultsToBoth() {
        assertEquals(TextAssistLanguage.BOTH, TextAssistLanguage.fromStoredValue(null))
        assertEquals(TextAssistLanguage.BOTH, TextAssistLanguage.fromStoredValue("unknown"))
        assertEquals(TextAssistLanguage.FIL, TextAssistLanguage.fromStoredValue("FIL"))
    }

    private fun typeWords(text: String, language: TextAssistLanguage): String =
        text.split(' ').fold("") { current, word ->
            TextCorrector.processOnSpace(current + word, language).updatedText
        }
}
