package com.example.blinkmorse

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TtsTextNormalizerTest {
    @Test
    fun lowercasesShortEnglishWordsAndPreservesEnglishPronounI() {
        mapOf(
            "HI" to "hi",
            "HI MOM" to "hi mom",
            "ME" to "me",
            "IN" to "in",
            "OR" to "or",
            "NO" to "no",
            "AM" to "am",
            "US" to "us",
            "I NEED WATER" to "I need water",
        ).forEach { (input, expected) ->
            assertEquals(expected, TtsTextNormalizer.normalizeForSpeech(input))
        }
    }

    @Test
    fun lowercasesFilipinoParticlesAndWords() {
        mapOf(
            "PO" to "po",
            "KO" to "ko",
            "MO" to "mo",
            "PA" to "pa",
            "NA" to "na",
            "SA" to "sa",
            "DI" to "di",
            "SAKIT ULO KO PO" to "sakit ulo ko po",
        ).forEach { (input, expected) ->
            assertEquals(expected, TtsTextNormalizer.normalizeForSpeech(input))
        }
    }

    @Test
    fun spellsOutTrueAcronymsButNotRealWords() {
        mapOf(
            "SOS" to "S O S",
            "NEED CR" to "need C R",
            "TURN ON AC" to "turn on A C",
            "CHECK BP AND IV" to "check B P and I V",
            "ICU" to "I C U",
            "ER" to "E R",
            "TV" to "T V",
            "PM" to "P M",
            "PH" to "P H",
            "ECG" to "E C G",
            "CPR" to "C P R",
            "MRI" to "M R I",
            "CT" to "C T",
            "ID" to "I D",
            "SMS" to "S M S",
            "ATM" to "A T M",
            "USB" to "U S B",
            "PIN" to "pin",
            "SIM" to "sim",
        ).forEach { (input, expected) ->
            assertEquals(expected, TtsTextNormalizer.normalizeForSpeech(input))
        }
    }

    @Test
    fun restoresUnambiguousContractionsAndOkay() {
        mapOf(
            "CANT BREATHE" to "can't breathe",
            "DONT GO" to "don't go",
            "WONT GO" to "won't go",
            "DIDNT GO" to "didn't go",
            "DOESNT GO" to "doesn't go",
            "ISNT HERE" to "isn't here",
            "ARENT HERE" to "aren't here",
            "HAVENT GONE" to "haven't gone",
            "HASNT GONE" to "hasn't gone",
            "COULDNT GO" to "couldn't go",
            "WOULDNT GO" to "wouldn't go",
            "SHOULDNT GO" to "shouldn't go",
            "IM TIRED" to "I'm tired",
            "IVE EATEN" to "I've eaten",
            "YOURE HERE" to "you're here",
            "THATS IT" to "that's it",
            "WHATS THAT" to "what's that",
            "LETS GO" to "let's go",
            "HES HERE" to "he's here",
            "SHES HERE" to "she's here",
            "THEYRE HERE" to "they're here",
            "OK" to "okay",
        ).forEach { (input, expected) ->
            assertEquals(expected, TtsTextNormalizer.normalizeForSpeech(input))
        }
    }

    @Test
    fun keepsAmbiguousWordsAsLowercaseWords() {
        mapOf(
            "I FEEL ILL" to "I feel ill",
            "ALL WELL" to "all well",
            "WE WERE HERE" to "we were here",
        ).forEach { (input, expected) ->
            assertEquals(expected, TtsTextNormalizer.normalizeForSpeech(input))
        }
    }

    @Test
    fun appliesTaglishPhoneticsOnlyForEnglishVoice() {
        assertEquals(
            "need nang water",
            TtsTextNormalizer.normalizeForSpeech("NEED NG WATER", "en-US"),
        )
        assertEquals(
            "manga gamot oh oh",
            TtsTextNormalizer.normalizeForSpeech("MGA GAMOT OO", "en-US"),
        )
        assertEquals(
            "mga gamot ng nanay oo",
            TtsTextNormalizer.normalizeForSpeech("MGA GAMOT NG NANAY OO", "fil-PH"),
        )
        assertEquals(
            "mga gamot oo",
            TtsTextNormalizer.normalizeForSpeech("MGA GAMOT OO", "tl-PH"),
        )
    }

    @Test
    fun removesDisplayBracketsAndPreservesPunctuationAndOrdinals() {
        mapOf(
            "[Yes] NEED WATER" to "yes need water",
            "[Need Water] " to "need water",
            "EMERGENCY HELP NEEDED!" to "emergency help needed!",
            "2ND FLOOR 5PM" to "2nd floor 5pm",
        ).forEach { (input, expected) ->
            assertEquals(expected, TtsTextNormalizer.normalizeForSpeech(input))
        }
    }

    @Test
    fun blankBracketOnlyAndWhitespaceInputsNormalizeToEmpty() {
        listOf("", "   ", "[]", "[ ]").forEach { input ->
            assertEquals("", TtsTextNormalizer.normalizeForSpeech(input))
        }
    }

    @Test
    fun preservesExistingApostropheContractionsAndRecognizesLocaleTags() {
        assertEquals("I'm don't", TtsTextNormalizer.normalizeForSpeech("I'M DON'T"))
        assertTrue(TtsTextNormalizer.isFilipinoLocaleTag("fil"))
        assertTrue(TtsTextNormalizer.isFilipinoLocaleTag("FIL-PH"))
        assertTrue(TtsTextNormalizer.isFilipinoLocaleTag("tl"))
        assertTrue(TtsTextNormalizer.isFilipinoLocaleTag("Tl-PH"))
        assertFalse(TtsTextNormalizer.isFilipinoLocaleTag("en-US"))
    }

    @Test
    fun acronymAndReplacementDictionariesDoNotOverlap() {
        assertTrue(TtsTextNormalizer.SPELLED_ACRONYMS.intersect(TtsTextNormalizer.CONTRACTION_MAP.keys).isEmpty())
        assertTrue(
            TtsTextNormalizer.SPELLED_ACRONYMS
                .intersect(TtsTextNormalizer.ENGLISH_VOICE_TAGLISH_PHONETICS.keys)
                .isEmpty(),
        )
    }
}
