package com.example.blinkmorse

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MorseDecoderDictionaryTest {

    @Test
    fun mainWorkspaceDictionaryExcludesQuickResponseAndOverlayCommands() {
        val forbiddenInMain = MorseDecoder.QUICK_RESPONSE_COMMANDS +
            MorseDecoder.MENU_ONLY_COMMANDS +
            setOf("<CLOSE>", "<SIREN>", "<NIGHT_CALL>", "<STATUS>")

        val leakedTokens = MorseDecoder.MORSE_MAP.values.filter { it in forbiddenInMain }
        assertTrue(
            "Main MORSE_MAP must not contain overlay or obsolete commands, found: $leakedTokens",
            leakedTokens.isEmpty()
        )
    }

    @Test
    fun legacyQuickResponseCombinationsDoNotResolveOnMainWorkspace() {
        val legacyQuickSequences = listOf(
            "---...", // legacy <PAIN>
            "----..", // legacy <REPOSITION>
            "-.-.-",  // <QUICK_SOS>
            "-.-.--", // legacy <WATER>
            "...--.", // legacy <TEMP>
            "......", // legacy <YES>
            "------", // legacy <NO>
            "..--..", // legacy <WAIT>
            "--..--", // legacy <PRIVACY>
            ".-..-.", // legacy <FAMILY>
            ".-.-.-", // legacy <NIGHT_CALL>
            "-...-",  // legacy <STATUS>
            ".--.-.", // menu-only <TEST1>
            ".-...-", // menu-only <DATALOGS>
            "..-.-"   // overlay-only <CLOSE>
        )

        for (seq in legacyQuickSequences) {
            assertNull(
                "Sequence '$seq' should not resolve in DecoderMode.MAIN",
                MorseDecoder.resolveSymbolSequence(seq, DecoderMode.MAIN)
            )
        }
    }

    @Test
    fun quickResponseOverlayResolvesAllQuickPhrasesAndBlocksMainWorkspaceFallback() {
        val expectedQuickPhrases = mapOf(
            "." to "<YES>",
            ".." to "<NO>",
            "-" to "<WATER>",
            "--" to "<PAIN>",
            "..." to "<REPOSITION>",
            "---" to "<TEMP>",
            ".-" to "<WAIT>",
            "-." to "<PRIVACY>",
            ".--" to "<FAMILY>",
            "-.-.-" to "<QUICK_SOS>",
            "---.-" to "<MENU>",
            "..-.." to "<HELP>",
            "..-.-" to "<CLOSE>"
        )

        for ((seq, expected) in expectedQuickPhrases) {
            assertEquals(
                expected,
                MorseDecoder.resolveSymbolSequence(seq, DecoderMode.QUICK_RESPONSE)
            )
        }

        // Standard letters/numbers and main workspace editing commands must NOT leak via fallback
        val workspaceOnlySequences = listOf(".-..", "....", "....-", "..--", "...-.", ".-.-", "...---", ".-.-.")
        for (seq in workspaceOnlySequences) {
            assertNull(
                "Sequence '$seq' should not fall back to MORSE_MAP in DecoderMode.QUICK_RESPONSE",
                MorseDecoder.resolveSymbolSequence(seq, DecoderMode.QUICK_RESPONSE)
            )
        }
    }

    @Test
    fun menuOverlayResolvesOnlyMenuAndNavigationCommands() {
        assertEquals("<TEST1>", MorseDecoder.resolveSymbolSequence(".--.-.", DecoderMode.MENU))
        assertEquals("<DATALOGS>", MorseDecoder.resolveSymbolSequence(".-...-", DecoderMode.MENU))
        assertEquals("<HELP>", MorseDecoder.resolveSymbolSequence("..-..", DecoderMode.MENU))
        assertEquals("<CLOSE>", MorseDecoder.resolveSymbolSequence("..-.-", DecoderMode.MENU))

        // Typing and quick responses must not resolve in Menu overlay
        val blockedInMenu = listOf(".", "-", "..", "--", ".-..", "...---", "-.-.-")
        for (seq in blockedInMenu) {
            assertNull(
                "Sequence '$seq' should not resolve in DecoderMode.MENU",
                MorseDecoder.resolveSymbolSequence(seq, DecoderMode.MENU)
            )
        }
    }

    @Test
    fun shortcutsOverlayResolvesOnlyCloseMenuAndHelpCommands() {
        assertEquals("<CLOSE>", MorseDecoder.resolveSymbolSequence("..-.-", DecoderMode.SHORTCUTS))
        assertEquals("<MENU>", MorseDecoder.resolveSymbolSequence("---.-", DecoderMode.SHORTCUTS))
        assertEquals("<HELP>", MorseDecoder.resolveSymbolSequence("..-..", DecoderMode.SHORTCUTS))
        listOf(".", "-", "..", "--", ".-..", "..--", "...-.").forEach { sequence ->
            assertNull(
                "Sequence '$sequence' should not resolve in DecoderMode.SHORTCUTS",
                MorseDecoder.resolveSymbolSequence(sequence, DecoderMode.SHORTCUTS),
            )
        }
    }

    @Test
    fun mainWorkspaceStillResolvesStandardAlphabetNumbersAndCoreControls() {
        assertEquals("E", MorseDecoder.resolveSymbolSequence(".", DecoderMode.MAIN))
        assertEquals("T", MorseDecoder.resolveSymbolSequence("-", DecoderMode.MAIN))
        assertEquals("S", MorseDecoder.resolveSymbolSequence("...", DecoderMode.MAIN))
        assertEquals("O", MorseDecoder.resolveSymbolSequence("---", DecoderMode.MAIN))
        assertEquals("4", MorseDecoder.resolveSymbolSequence("....-", DecoderMode.MAIN))
        assertEquals("8", MorseDecoder.resolveSymbolSequence("---..", DecoderMode.MAIN))
        assertEquals(" ", MorseDecoder.resolveSymbolSequence("..--", DecoderMode.MAIN))
        assertEquals("<BS>", MorseDecoder.resolveSymbolSequence("...-.", DecoderMode.MAIN))
        assertEquals("<SPEAK>", MorseDecoder.resolveSymbolSequence(".-.-", DecoderMode.MAIN))
        assertEquals("<CLEAR>", MorseDecoder.resolveSymbolSequence("...---", DecoderMode.MAIN))
        assertEquals("<MENU>", MorseDecoder.resolveSymbolSequence("---.-", DecoderMode.MAIN))
        assertEquals("<HELP>", MorseDecoder.resolveSymbolSequence("..-..", DecoderMode.MAIN))
        assertEquals("<TOGGLE_KEYPAD>", MorseDecoder.resolveSymbolSequence(".-.-.", DecoderMode.MAIN))

        // Quick response tokens must never appear in standard letters
        assertFalse(MorseDecoder.MORSE_MAP.containsValue("<YES>"))
    }
}
