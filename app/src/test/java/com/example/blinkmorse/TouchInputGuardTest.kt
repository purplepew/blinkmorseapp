package com.example.blinkmorse

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TouchInputGuardTest {

    @Test
    fun touchInputIsDisabledByDefaultAndDuringTest1() {
        assertFalse(TouchInputGuard.isTouchInputAllowed(false, false))
        assertTrue(TouchInputGuard.isTouchInputAllowed(true, false))
        assertFalse(TouchInputGuard.isTouchInputAllowed(true, true))
        assertFalse(TouchInputGuard.isTouchInputAllowed(false, true))
    }

    @Test
    fun mainGridTokensAreAllowedOnlyOnMainScreen() {
        val mainTokens = listOf("A", "5", " ", "<BS>", "<SPEAK>", "<CLEAR>")
        val otherScreens = listOf("help", "menu", "shortcuts", "intro")

        mainTokens.forEach { token ->
            assertTrue("$token should be allowed on main", TouchInputGuard.isTouchTokenAllowedOnScreen(token, "main"))
            otherScreens.forEach { screen ->
                assertFalse("$token should be blocked on $screen", TouchInputGuard.isTouchTokenAllowedOnScreen(token, screen))
            }
        }
        assertFalse(TouchInputGuard.isTouchTokenAllowedOnScreen("<MENU>", "main"))
    }

    @Test
    fun quickResponseTokensAreAllowedOnlyOnHelpScreen() {
        val otherScreens = listOf("main", "menu", "shortcuts", "intro")

        QUICK_RESPONSE_ITEMS.forEach { item ->
            assertTrue(
                "${item.command} should be allowed on help",
                TouchInputGuard.isTouchTokenAllowedOnScreen(item.command, "help"),
            )
            otherScreens.forEach { screen ->
                assertFalse(
                    "${item.command} should be blocked on $screen",
                    TouchInputGuard.isTouchTokenAllowedOnScreen(item.command, screen),
                )
            }
        }

        QUICK_RESPONSE_ITEMS.forEach { item ->
            assertTrue(item.icon.isNotBlank())
            assertTrue(item.name.isNotBlank())
            assertTrue(item.description.isNotBlank())
        }
    }

    @Test
    fun displayedSymbolsPreferLiveBlinkBuffer() {
        assertEquals("...", TouchInputGuard.resolveDisplayedSymbols("...", ".-"))
        assertEquals(".-", TouchInputGuard.resolveDisplayedSymbols("", ".-"))
        assertEquals("", TouchInputGuard.resolveDisplayedSymbols("", ""))
    }

    @Test
    fun clearTapRequiresConfirmationWithinThreeSeconds() {
        val (emptyState, emptyOutcome) =
            TouchInputGuard.handleClearTap("", ClearConfirmState(100L), 200L)
        assertEquals(ClearTapOutcome.BOARD_EMPTY, emptyOutcome)
        assertEquals(ClearConfirmState(), emptyState)

        val (armedState, firstTapOutcome) =
            TouchInputGuard.handleClearTap("text", ClearConfirmState(), 1_000L)
        assertEquals(ClearTapOutcome.ARMED, firstTapOutcome)
        assertEquals(ClearConfirmState(1_000L), armedState)

        val (disarmedState, secondTapOutcome) =
            TouchInputGuard.handleClearTap("text", armedState, 4_000L)
        assertEquals(ClearTapOutcome.CONFIRMED_CLEAR, secondTapOutcome)
        assertEquals(ClearConfirmState(), disarmedState)
    }

    @Test
    fun expiredClearConfirmationSafelyRearms() {
        val expiredState = ClearConfirmState(1_000L)
        assertFalse(expiredState.isArmed(4_001L))
        assertFalse(expiredState.isArmed(999L))

        val (rearmedState, outcome) =
            TouchInputGuard.handleClearTap("text", expiredState, 4_001L)
        assertEquals(ClearTapOutcome.ARMED, outcome)
        assertEquals(ClearConfirmState(4_001L), rearmedState)
    }

    @Test
    fun touchableTileMappingsMatchDecoderDictionariesAndFitBuffer() {
        val expectedMainItems = buildMap {
            MorseDecoder.MORSE_MAP.forEach { (morse, command) ->
                if (command.length == 1 && command[0].isLetterOrDigit()) put(command, morse)
            }
            put("<SPEAK>", ".-.-")
            put(" ", "..--")
            put("<BS>", "...-.")
            put("<CLEAR>", "...---")
        }

        expectedMainItems.forEach { (command, morse) ->
            assertEquals(command, MorseDecoder.MORSE_MAP[morse])
            assertTrue("$command exceeds the live buffer", morse.length <= 6)
        }
        assertEquals(40, expectedMainItems.size)

        QUICK_RESPONSE_ITEMS.forEach { item ->
            assertEquals(item.command, MorseDecoder.QUICK_MODE_MAP[item.morseCode])
            assertTrue("${item.command} exceeds the live buffer", item.morseCode.length <= 6)
        }
        assertEquals(MorseDecoder.QUICK_RESPONSE_COMMANDS, QUICK_RESPONSE_ITEMS.map { it.command }.toSet())
    }
}
