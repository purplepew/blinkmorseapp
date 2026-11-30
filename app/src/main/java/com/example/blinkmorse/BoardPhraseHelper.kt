package com.example.blinkmorse

data class SpeakPreparation(
    val spokenPhrase: String,
    val updatedBoardText: String,
    val isRepeat: Boolean,
    val appliedCorrection: AppliedCorrection? = null
)

object BoardPhraseHelper {

    fun activeDraftLine(boardText: String): String {
        val lastIndex = boardText.lastIndexOf('\n')
        if (lastIndex == -1) return boardText
        if (lastIndex == boardText.length - 1) return ""
        return boardText.substring(lastIndex + 1)
    }

    fun lastNonBlankLine(boardText: String): String? {
        return boardText.lines().reversed().firstOrNull { it.isNotBlank() }?.trim()
    }

    fun prepareSpeak(
        boardText: String,
        language: TextAssistLanguage,
        textAssistEnabled: Boolean
    ): SpeakPreparation {
        val activeLine = activeDraftLine(boardText)
        if (activeLine.isNotBlank()) {
            val prefixIndex = boardText.lastIndexOf('\n')
            val prefix = if (prefixIndex != -1) boardText.substring(0, prefixIndex + 1) else ""
            
            var correction: AppliedCorrection? = null
            val finalizedActiveLine = if (textAssistEnabled) {
                val result = TextCorrector.processTrailingWord(activeLine, language)
                correction = result.appliedCorrection
                result.updatedText
            } else {
                activeLine
            }
            
            val spokenPhrase = finalizedActiveLine.trim()
            val updatedBoardText = prefix + finalizedActiveLine.trimEnd() + "\n"
            
            return SpeakPreparation(spokenPhrase, updatedBoardText, false, correction)
        } else {
            val lastLine = lastNonBlankLine(boardText)
            return if (lastLine != null) {
                SpeakPreparation(lastLine, boardText, true, null)
            } else {
                SpeakPreparation("", boardText, false, null)
            }
        }
    }

    fun appendQuickResponseTag(boardText: String, tag: String): String {
        val trimmed = boardText.trimEnd()
        return if (trimmed.isEmpty()) {
            "$tag\n"
        } else {
            "$trimmed\n$tag\n"
        }
    }
}
