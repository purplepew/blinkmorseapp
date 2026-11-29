package com.example.blinkmorse

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class DecoderMode {
    MAIN,
    QUICK_RESPONSE,
    MENU,
    SHORTCUTS
}

class MorseDecoder(
    private val coroutineScope: CoroutineScope,
    private val onSymbolUpdated: (String) -> Unit,
    private val onAbort: () -> Unit,
    private val onCharacterDecoded: (decodedChar: String, currentSymbols: String, isError: Boolean) -> Unit
) {
    companion object {
        const val MORSE_CHARACTER_GAP_MS = 2500L

        // Main workspace dictionary: alphanumeric characters and workspace/navigation controls only
        val MORSE_MAP = mapOf(
            ".-" to "A", "-..." to "B", "-.-." to "C", "-.." to "D", "." to "E",
            "..-." to "F", "--." to "G", "...." to "H", ".." to "I", ".---" to "J",
            "-.-" to "K", ".-.." to "L", "--" to "M", "-." to "N", "---" to "O",
            ".--." to "P", "--.-" to "Q", ".-." to "R", "..." to "S", "-" to "T",
            "..-" to "U", "...-" to "V", ".--" to "W", "-..-" to "X", "-.--" to "Y",
            "--.." to "Z",
            "-----" to "0", ".----" to "1", "..---" to "2", "...--" to "3",
            "....-" to "4", "....." to "5", "-...." to "6", "--..." to "7",
            "---.." to "8", "----." to "9",
            "---.-" to "<MENU>",          // Open Menu overlay
            "..--" to " ",                // Dedicated space command
            "...-." to "<BS>",            // Backspace command
            ".-.-" to "<SPEAK>",          // Speak decoded text command
            "...---" to "<CLEAR>",        // Clear All Board command
            "..-.." to "<HELP>",          // Open Quick Response overlay
            ".-.-." to "<TOGGLE_KEYPAD>"  // Toggle ABC / 123 keypad
        )

        // Quick-Response Mode dictionary used exclusively while Help overlay is open
        val QUICK_MODE_MAP = mapOf(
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

        // Menu overlay dictionary used exclusively while Menu modal is open
        val MENU_MODE_MAP = mapOf(
            ".--.-." to "<TEST1>",        // Start/Cancel Testing
            ".-...-" to "<DATALOGS>",     // Open Data Logs manager
            "..-.." to "<HELP>",          // Switch to Quick Response overlay
            "..-.-" to "<CLOSE>"          // Close Menu modal
        )

        val SHORTCUTS_MODE_MAP = mapOf(
            "..-.-" to "<CLOSE>",
            "---.-" to "<MENU>",
            "..-.." to "<HELP>",
        )

        val QUICK_RESPONSE_COMMANDS = setOf(
            "<YES>",
            "<NO>",
            "<WATER>",
            "<PAIN>",
            "<REPOSITION>",
            "<TEMP>",
            "<WAIT>",
            "<PRIVACY>",
            "<FAMILY>",
            "<QUICK_SOS>"
        )

        val MENU_ONLY_COMMANDS = setOf(
            "<TEST1>",
            "<DATALOGS>"
        )

        fun resolveSymbolSequence(
            symbols: String,
            mode: DecoderMode,
            isStrictMode: Boolean = false
        ): String? {
            if (isStrictMode) {
                return MORSE_MAP[symbols]
            }
            return when (mode) {
                DecoderMode.MAIN -> MORSE_MAP[symbols]
                DecoderMode.QUICK_RESPONSE -> QUICK_MODE_MAP[symbols]
                DecoderMode.MENU -> MENU_MODE_MAP[symbols]
                DecoderMode.SHORTCUTS -> SHORTCUTS_MODE_MAP[symbols]
            }
        }
    }

    private var currentSymbols = ""
    val currentSequence: String get() = currentSymbols
    private var timeoutJob: Job? = null

    var isStrictMode = false
    var decoderMode: DecoderMode = DecoderMode.MAIN
    var characterGapMs: Long = MORSE_CHARACTER_GAP_MS

    fun addSymbol(symbol: String): Boolean {
        currentSymbols += symbol

        if (currentSymbols.length >= 7) {
            timeoutJob?.cancel()
            val overflowSeq = currentSymbols
            currentSymbols = ""
            notifySymbolUpdated()

            if (isStrictMode) {
                // Strict Evaluation Mode: Treat >= 7 blinks as a definitive error (#)
                onCharacterDecoded("#", overflowSeq, true)
                return true // Accept the blink (no manual abort buzz inside addSymbol)
            } else {
                // Standard Mode: Wipe buffer and rollback
                onAbort()
                return false
            }
        }

        notifySymbolUpdated()
        resetTimeout()
        return true // Returns true to indicate normal blink accepted
    }

    fun popLastSymbol(restartTimeout: Boolean = true): String? {
        if (currentSymbols.isEmpty()) return null
        val removed = currentSymbols.last().toString()
        currentSymbols = currentSymbols.dropLast(1)
        notifySymbolUpdated()
        if (currentSymbols.isEmpty()) {
            timeoutJob?.cancel()
        } else if (restartTimeout) {
            resetTimeout()
        }
        return removed
    }

    fun pauseTimeout() {
        timeoutJob?.cancel()
    }

    fun resumeTimeout() {
        if (currentSymbols.isNotEmpty()) {
            resetTimeout()
        }
    }

    private fun resetTimeout() {
        timeoutJob?.cancel()
        timeoutJob = coroutineScope.launch(Dispatchers.Main) {
            delay(characterGapMs)
            decodeCurrent()
        }
    }

    private fun decodeCurrent() {
        if (currentSymbols.isNotEmpty()) {
            val seq = currentSymbols
            val decodedChar = resolveSymbolSequence(
                symbols = seq,
                mode = decoderMode,
                isStrictMode = isStrictMode
            )

            currentSymbols = ""
            notifySymbolUpdated()

            if (isStrictMode) {
                // In Strict Mode, unmapped strings OR any control prosigns (starting with '<' or equals ' ')
                // are illegal and result in the error token '#'
                if (decodedChar == null || decodedChar.startsWith("<") || decodedChar == " ") {
                    Log.d("BlinkMorse", "Strict Mode Reject: '$seq' -> mapped to '$decodedChar'. Emitting '#'.")
                    onCharacterDecoded("#", seq, true)
                } else {
                    Log.d("BlinkMorse", "Character Decoded: '$decodedChar' (from symbols: $seq)")
                    onCharacterDecoded(decodedChar, seq, false)
                }
            } else {
                // Normal Mode (strictly scoped to the active decoderMode dictionary)
                if (decodedChar != null) {
                    Log.d("BlinkMorse", "Character Decoded: '$decodedChar' (from symbols: $seq, mode=$decoderMode)")
                    onCharacterDecoded(decodedChar, seq, false)
                } else {
                    Log.d("BlinkMorse", "Unrecognized sequence: '$seq' (mode=$decoderMode). Sending empty string.")
                    onCharacterDecoded("", seq, false) // Empty string signifies invalid sequence
                }
            }
        }
    }

    private fun notifySymbolUpdated() {
        coroutineScope.launch(Dispatchers.Main) {
            onSymbolUpdated(currentSymbols)
        }
    }

    fun clear() {
        timeoutJob?.cancel()
        currentSymbols = ""
        notifySymbolUpdated()
    }
}
