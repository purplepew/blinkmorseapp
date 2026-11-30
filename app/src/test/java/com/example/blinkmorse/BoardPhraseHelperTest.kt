package com.example.blinkmorse

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BoardPhraseHelperTest {

    @Test
    fun testActiveDraftLine() {
        assertEquals("hello", BoardPhraseHelper.activeDraftLine("hello"))
        assertEquals("world", BoardPhraseHelper.activeDraftLine("hello\nworld"))
        assertEquals("", BoardPhraseHelper.activeDraftLine("hello\n"))
        assertEquals("test", BoardPhraseHelper.activeDraftLine("\n\ntest"))
    }

    @Test
    fun testLastNonBlankLine() {
        assertEquals("hello", BoardPhraseHelper.lastNonBlankLine("hello"))
        assertEquals("hello", BoardPhraseHelper.lastNonBlankLine("hello\n  \n"))
        assertEquals("world", BoardPhraseHelper.lastNonBlankLine("hello\nworld"))
        assertEquals("world", BoardPhraseHelper.lastNonBlankLine("hello\nworld\n"))
        assertNull(BoardPhraseHelper.lastNonBlankLine("   \n\n"))
        assertNull(BoardPhraseHelper.lastNonBlankLine(""))
    }

    @Test
    fun testPrepareSpeak_withActiveLine() {
        val boardText = "hello\nworld"
        val result = BoardPhraseHelper.prepareSpeak(boardText, TextAssistLanguage.OFF, false)
        assertEquals("world", result.spokenPhrase)
        assertEquals("hello\nworld\n", result.updatedBoardText)
        assertEquals(false, result.isRepeat)
    }

    @Test
    fun testPrepareSpeak_trailingWordExpansion() {
        val boardText = "hello wter"
        val result = BoardPhraseHelper.prepareSpeak(boardText, TextAssistLanguage.EN, true)
        assertEquals("hello WATER", result.spokenPhrase) // wter -> WATER (fuzzy)
        assertEquals("hello WATER\n", result.updatedBoardText)
        assertEquals(false, result.isRepeat)
    }
    
    @Test
    fun testPrepareSpeak_isRepeat() {
        val boardText = "hello\nworld\n"
        val result = BoardPhraseHelper.prepareSpeak(boardText, TextAssistLanguage.OFF, false)
        assertEquals("world", result.spokenPhrase)
        assertEquals("hello\nworld\n", result.updatedBoardText)
        assertEquals(true, result.isRepeat)
    }

    @Test
    fun testPrepareSpeak_emptyBoard() {
        val result = BoardPhraseHelper.prepareSpeak("", TextAssistLanguage.OFF, false)
        assertEquals("", result.spokenPhrase)
        assertEquals("", result.updatedBoardText)
        assertEquals(false, result.isRepeat)
    }

    @Test
    fun testAppendQuickResponseTag() {
        assertEquals("[SOS]\n", BoardPhraseHelper.appendQuickResponseTag("", "[SOS]"))
        assertEquals("hello\n[SOS]\n", BoardPhraseHelper.appendQuickResponseTag("hello", "[SOS]"))
        assertEquals("hello\n[SOS]\n", BoardPhraseHelper.appendQuickResponseTag("hello\n", "[SOS]"))
        assertEquals("hello\n[SOS]\n", BoardPhraseHelper.appendQuickResponseTag("hello \n", "[SOS]"))
    }
}