package com.example.blinkmorse

const val TOUCH_PREVIEW_DURATION_MS = 750L
const val CLEAR_CONFIRM_WINDOW_MS = 3000L

enum class ClearTapOutcome {
    BOARD_EMPTY,
    ARMED,
    CONFIRMED_CLEAR,
}

data class ClearConfirmState(val armedAtMs: Long? = null) {
    fun isArmed(nowMs: Long): Boolean =
        armedAtMs?.let { nowMs >= it && nowMs - it <= CLEAR_CONFIRM_WINDOW_MS } == true
}

data class QuickResponseItem(val command: String, val morseCode: String)

val QUICK_RESPONSE_ITEMS = listOf(
    QuickResponseItem("<YES>", "."),
    QuickResponseItem("<NO>", ".."),
    QuickResponseItem("<WATER>", "-"),
    QuickResponseItem("<PAIN>", "--"),
    QuickResponseItem("<REPOSITION>", "..."),
    QuickResponseItem("<TEMP>", "---"),
    QuickResponseItem("<WAIT>", ".-"),
    QuickResponseItem("<PRIVACY>", "-."),
    QuickResponseItem("<FAMILY>", ".--"),
    QuickResponseItem("<QUICK_SOS>", "-.-.-"),
)

object TouchInputGuard {
    const val TOUCH_PREVIEW_DURATION_MS = com.example.blinkmorse.TOUCH_PREVIEW_DURATION_MS
    const val CLEAR_CONFIRM_WINDOW_MS = com.example.blinkmorse.CLEAR_CONFIRM_WINDOW_MS

    fun isTouchInputAllowed(touchInputEnabled: Boolean, isTest1Active: Boolean): Boolean =
        touchInputEnabled && !isTest1Active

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
