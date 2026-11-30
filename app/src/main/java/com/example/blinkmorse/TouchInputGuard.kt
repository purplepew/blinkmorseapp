package com.example.blinkmorse

const val TOUCH_PREVIEW_DURATION_MS = 750L
const val CLEAR_CONFIRM_WINDOW_MS = 3000L
const val CLEAR_CONFIRM_HINT = "TAP CLEAR AGAIN TO ERASE"

enum class ClearTapOutcome {
    BOARD_EMPTY,
    ARMED,
    CONFIRMED_CLEAR,
}

data class ClearConfirmState(val armedAtMs: Long? = null) {
    fun isArmed(nowMs: Long): Boolean =
        armedAtMs?.let { nowMs >= it && nowMs - it <= CLEAR_CONFIRM_WINDOW_MS } == true
}

data class QuickResponseItem(
    val command: String,
    val morseCode: String,
    val icon: String,
    val name: String,
    val description: String,
)

val QUICK_RESPONSE_ITEMS = listOf(
    QuickResponseItem("<YES>", ".", "✅", "Yes", "Speak: Yes. (1 Dot)"),
    QuickResponseItem("<NO>", "..", "❌", "No", "Speak: No. (2 Dots)"),
    QuickResponseItem("<WATER>", "-", "💧", "Need Water", "Speak: I need water. (1 Dash)"),
    QuickResponseItem("<PAIN>", "--", "⚡", "Pain Alert", "Speak: I am experiencing sharp pain. (2 Dashes)"),
    QuickResponseItem("<REPOSITION>", "...", "🔄", "Reposition Request", "Speak: Please adjust my position or bed angle."),
    QuickResponseItem("<TEMP>", "---", "🌡️", "Temperature", "Speak: Adjust blanket or thermostat."),
    QuickResponseItem("<WAIT>", ".-", "⏳", "Give Me A Moment", "Speak: Thinking, please wait."),
    QuickResponseItem("<PRIVACY>", "-.", "🤫", "Privacy Request", "Speak: Quiet time alone, please."),
    QuickResponseItem("<FAMILY>", ".--", "💖", "Family Message", "Speak: I love you and thank you."),
    QuickResponseItem("<QUICK_SOS>", "-.-.-", "🆘", "Quick SOS", "EMERGENCY HELP NEEDED! (Auto-Speak)"),
)

object TouchInputGuard {
    const val TOUCH_PREVIEW_DURATION_MS = com.example.blinkmorse.TOUCH_PREVIEW_DURATION_MS
    const val CLEAR_CONFIRM_WINDOW_MS = com.example.blinkmorse.CLEAR_CONFIRM_WINDOW_MS

    fun isTouchInputAllowed(touchInputEnabled: Boolean, isTest1Active: Boolean): Boolean =
        touchInputEnabled && !isTest1Active

    fun isTouchTokenAllowedOnScreen(token: String, currentScreen: String): Boolean = when {
        token in MorseDecoder.QUICK_RESPONSE_COMMANDS -> currentScreen == "help"
        currentScreen == "main" ->
            (token.length == 1 && token[0].isLetterOrDigit()) ||
                token == " " ||
                token in setOf("<BS>", "<SPEAK>", "<CLEAR>")
        else -> false
    }

    fun resolveDisplayedSymbols(liveBlinkSymbols: String, touchPreviewSymbols: String): String =
        liveBlinkSymbols.ifEmpty { touchPreviewSymbols }

    fun handleClearTap(
        decodedText: String,
        state: ClearConfirmState,
        nowMs: Long,
    ): Pair<ClearConfirmState, ClearTapOutcome> = when {
        decodedText.isEmpty() -> ClearConfirmState(null) to ClearTapOutcome.BOARD_EMPTY
        state.isArmed(nowMs) -> ClearConfirmState(null) to ClearTapOutcome.CONFIRMED_CLEAR
        else -> ClearConfirmState(nowMs) to ClearTapOutcome.ARMED
    }
}
