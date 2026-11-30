package com.example.blinkmorse

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.WindowManager
import android.widget.GridLayout
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.blinkmorse.ui.theme.BlinkMorseTheme
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarkerResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.Executors

const val TEST_1_TARGET_LENGTH = 45
const val CALIBRATION_BLINK_TARGET = 5
const val TEST_1_TARGET_STRING = "SOSSOSSOSSOSSOSSOSSOSSOSSOSSOSSOSSOSSOSSOSSOS"

enum class AppState {
    CALIBRATING_SHORT,
    CALIBRATING_LONG,
    CALIBRATION_FAILED,
    READY_TYPING
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge()
        setContent {
            BlinkMorseTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color.Black // Enforce Dark Theme
                ) {
                    CameraScreen()
                }
            }
        }
    }
}

// Extension function to show the BottomSheetDialog with the XML layout
fun showCheatSheetBottomSheet(context: Context) {
    val bottomSheetDialog = BottomSheetDialog(context)
    val view = LayoutInflater.from(context).inflate(R.layout.layout_cheat_sheet, null)

    // Remove background dimming so the live buffer and camera remain visible behind it
    bottomSheetDialog.window?.setDimAmount(0f)

    // Setup Close Button
    view.findViewById<ImageButton>(R.id.btnClose).setOnClickListener {
        bottomSheetDialog.dismiss()
    }

    // Populate Alphabet Grid (4 columns)
    val gridAlphabet = view.findViewById<GridLayout>(R.id.gridAlphabet)
    val alphabetMap = mapOf(
        "A" to ".-", "B" to "-...", "C" to "-.-.", "D" to "-..", "E" to ".",
        "F" to "..-.", "G" to "--.", "H" to "....", "I" to "..", "J" to ".---",
        "K" to "-.-", "L" to ".-..", "M" to "--", "N" to "-.", "O" to "---",
        "P" to ".--.", "Q" to "--.-", "R" to ".-.", "S" to "...", "T" to "-",
        "U" to "..-", "V" to "...-", "W" to ".--", "X" to "-..-", "Y" to "-.--", "Z" to "--.."
    )
    alphabetMap.forEach { (letter, code) ->
        val tv = TextView(context).apply {
            text = String.format(Locale.US, "%s: %s", letter, code)
            setTextColor(AndroidColor.WHITE)
            textSize = 14f // Condensed text size
            setPadding(0, 4, 8, 4) // Condensed padding
        }
        val params = GridLayout.LayoutParams(
            GridLayout.spec(GridLayout.UNDEFINED, 1f),
            GridLayout.spec(GridLayout.UNDEFINED, 1f)
        )
        gridAlphabet.addView(tv, params)
    }

    // Populate Numbers Grid (5 columns)
    val gridNumbers = view.findViewById<GridLayout>(R.id.gridNumbers)
    val numbersMap = mapOf(
        "1" to ".----", "2" to "..---", "3" to "...--", "4" to "....-", "5" to ".....",
        "6" to "-....", "7" to "--...", "8" to "---..", "9" to "----.", "0" to "-----"
    )
    numbersMap.forEach { (number, code) ->
        val tv = TextView(context).apply {
            text = String.format(Locale.US, "%s: %s", number, code)
            setTextColor(AndroidColor.WHITE)
            textSize = 14f // Condensed text size
            setPadding(0, 4, 8, 4) // Condensed padding
        }
        val params = GridLayout.LayoutParams(
            GridLayout.spec(GridLayout.UNDEFINED, 1f),
            GridLayout.spec(GridLayout.UNDEFINED, 1f)
        )
        gridNumbers.addView(tv, params)
    }

    bottomSheetDialog.setContentView(view)

    // Limit Height to max 45% of screen
    bottomSheetDialog.setOnShowListener { dialog ->
        val d = dialog as BottomSheetDialog
        val bottomSheet = d.findViewById<android.view.View>(com.google.android.material.R.id.design_bottom_sheet)
        bottomSheet?.let {
            val behavior = com.google.android.material.bottomsheet.BottomSheetBehavior.from(it)
            val displayMetrics = context.resources.displayMetrics
            val screenHeight = displayMetrics.heightPixels
            behavior.maxHeight = (screenHeight * 0.45).toInt()
            behavior.state = com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED
        }
    }

    bottomSheetDialog.show()
}

@Composable
fun CameraScreen() {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasCameraPermission = isGranted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    if (hasCameraPermission) {
        BlinkMorseUI()
    } else {
        Box(
            modifier = Modifier.fillMaxSize().background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                Text("Request Camera Permission", color = Color.White)
            }
        }
    }
}

@Composable
fun BlinkMorseUI() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()

    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    val blinkDetector = remember { BlinkDetector() }
    val blinkDetectorLock = remember { Any() }
    val lastFrameFaceDetected = remember { AtomicReference<Boolean?>(null) }
    val isMenuVisible = remember { AtomicBoolean(false) }
    val adaptiveThreshold = remember { AdaptiveThreshold() }
    val sessionLogger = remember { SessionLogger() }
    
    val appPreferences = remember { AppPreferences.from(context) }
    val hasCalibration = remember { appPreferences.loadCalibration(adaptiveThreshold) }
    
    var hasSavedCalibration by remember { mutableStateOf(hasCalibration) }
    var currentScreen by rememberSaveable { mutableStateOf(if (hasCalibration) "main" else "intro") }
    SideEffect { isMenuVisible.set(currentScreen == "menu") }
    var appState by remember { mutableStateOf(if (hasCalibration) AppState.READY_TYPING else AppState.CALIBRATING_SHORT) }
    var promptMessage by remember { mutableStateOf(if (hasCalibration) "Typing Mode" else "Perform $CALIBRATION_BLINK_TARGET short blinks (dots) [0/$CALIBRATION_BLINK_TARGET]") }

    var shortCalibCount by remember { mutableIntStateOf(if (hasCalibration) CALIBRATION_BLINK_TARGET else 0) }
    var longCalibCount by remember { mutableIntStateOf(if (hasCalibration) CALIBRATION_BLINK_TARGET else 0) }
    var consecutiveLongBlinks by remember { mutableIntStateOf(0) }

    // Calibration dead-zone, gated audio, and hands-free undo state
    var calibrationHoldStage by remember { mutableStateOf(CalibrationHoldStage.NONE) }
    var shortSampleDurations by remember { mutableStateOf<List<Long>>(emptyList()) }
    var longSampleDurations by remember { mutableStateOf<List<Long>>(emptyList()) }
    var calibrationStatusHint by remember { mutableStateOf("") }
    var calibrationHoldLabel by remember { mutableStateOf("") }

    // Main workspace dead-zone, gated audio, and hands-free undo / cancel state
    var typingHoldStage by remember { mutableStateOf(TypingHoldStage.NONE) }
    var typingHoldLabel by remember { mutableStateOf("") }
    var typingStatusHint by remember { mutableStateOf("") }
    var isDecoderTimeoutPaused by remember { mutableStateOf(false) }

    var currentSymbols by remember { mutableStateOf("") }
    var decodedText by remember { mutableStateOf(appPreferences.savedBoardText) }
    var hasPatientBlinkInActiveLine by remember { mutableStateOf(appPreferences.savedBoardHasPatientBlink) }
    var historyEntries by remember { mutableStateOf(CommunicationHistoryStore.load(context)) }

    var thresholdInfo by remember {
        mutableStateOf(
            if (hasCalibration) {
                String.format(
                    Locale.US,
                    "Threshold: %.0f ms | Short: %.0f ms | Long: %.0f ms",
                    adaptiveThreshold.threshold,
                    adaptiveThreshold.shortCenter,
                    adaptiveThreshold.longCenter
                )
            } else {
                "Threshold: --- | Short: --- | Long: ---"
            }
        )
    }
    var faceDetectedState by remember { mutableStateOf<Boolean?>(null) }
    var isTest1Active by remember { mutableStateOf(false) }

    // Persist decodedText and hasPatientBlinkInActiveLine
    LaunchedEffect(decodedText, hasPatientBlinkInActiveLine, isTest1Active) {
        if (!isTest1Active) {
            appPreferences.savedBoardText = decodedText
            appPreferences.savedBoardHasPatientBlink = hasPatientBlinkInActiveLine
        }
    }
    var lastBlinkDuration by remember { mutableStateOf<Long?>(null) }
    var currentFps by remember { mutableIntStateOf(0) }
    var keypadMode by remember { mutableStateOf(KeypadMode.ABC) }
    var characterGapMs by remember { mutableStateOf(appPreferences.characterGapMs) }
    var showCameraPreview by remember { mutableStateOf(appPreferences.showCameraPreview) }
    var touchInputEnabled by remember { mutableStateOf(appPreferences.touchInputEnabled) }
    var touchPreviewSymbols by remember { mutableStateOf("") }
    var touchPreviewJob by remember { mutableStateOf<Job?>(null) }
    var flashJob by remember { mutableStateOf<Job?>(null) }
    var clearConfirmState by remember { mutableStateOf(ClearConfirmState()) }
    var clearConfirmJob by remember { mutableStateOf<Job?>(null) }
    var textAssistLanguage by remember { mutableStateOf(appPreferences.textAssistLanguage) }
    var lastAppliedCorrection by remember { mutableStateOf<AppliedCorrection?>(null) }
    
    // Camera State
    var boundCamera by remember { mutableStateOf<androidx.camera.core.Camera?>(null) }
    
    // UI Animation State
    var isFlashing by remember { mutableStateOf(false) }
    
    val toneGenerator = remember { ToneGenerator(AudioManager.STREAM_MUSIC, 100) }
    val calibrationAudioFeedback = remember { CalibrationAudioFeedback(context) }

    LaunchedEffect(typingStatusHint, clearConfirmState.armedAtMs) {
        if (typingStatusHint.isNotEmpty()) {
            val hint = typingStatusHint
            delay(if (hint == CLEAR_CONFIRM_HINT) CLEAR_CONFIRM_WINDOW_MS else 2000L)
            if (typingStatusHint == hint) typingStatusHint = ""
        }
    }

    var ttsController by remember { mutableStateOf<TtsController?>(null) }
    DisposableEffect(context) {
        val controller = TtsController(context, textAssistLanguage)
        ttsController = controller
        onDispose {
            controller.shutdown()
            ttsController = null
        }
    }

    LaunchedEffect(textAssistLanguage) {
        ttsController?.applyPreferredLanguage(textAssistLanguage)
    }

    fun speakText(
        text: String,
        utteranceId: String,
        forcedLanguageTag: String? = null,
    ) {
        ttsController?.speak(text, utteranceId, textAssistLanguage, forcedLanguageTag)
    }
    
    // Helper to transition UI between CALIBRATING and READY phases
    fun updateUIState(newState: AppState, message: String) {
        appState = newState
        promptMessage = message
    }

    val morseDecoderHolder = remember { arrayOfNulls<MorseDecoder>(1) }

    fun syncDecoderForScreen(screen: String) {
        val decoder = morseDecoderHolder[0] ?: return
        decoder.decoderMode = when (screen) {
            "help" -> DecoderMode.QUICK_RESPONSE
            "menu" -> DecoderMode.MENU
            "shortcuts", "history" -> DecoderMode.SHORTCUTS
            else -> DecoderMode.MAIN
        }
        decoder.isStrictMode = isTest1Active && screen == "main"
    }

    fun clearTouchPreview() {
        touchPreviewJob?.cancel()
        touchPreviewJob = null
        touchPreviewSymbols = ""
    }

    fun disarmClearConfirm() {
        clearConfirmJob?.cancel()
        clearConfirmJob = null
        clearConfirmState = ClearConfirmState()
        if (typingStatusHint == CLEAR_CONFIRM_HINT) {
            typingStatusHint = ""
        }
    }

    fun navigateToScreen(targetScreen: String) {
        val screenChanged = currentScreen != targetScreen
        currentScreen = targetScreen
        syncDecoderForScreen(targetScreen)
        if (screenChanged) {
            clearTouchPreview()
            disarmClearConfirm()
            morseDecoderHolder[0]?.clear()
            adaptiveThreshold.clearStagedBlinks()
            typingHoldStage = TypingHoldStage.NONE
            typingHoldLabel = ""
            isDecoderTimeoutPaused = false
        }
    }

    fun toggleTest1() {
        clearTouchPreview()
        disarmClearConfirm()
        if (isTest1Active) {
            isTest1Active = false
            lastAppliedCorrection = null
            navigateToScreen("main")
            morseDecoderHolder[0]?.isStrictMode = false
            updateUIState(AppState.READY_TYPING, "Typing Mode")
        } else {
            isTest1Active = true
            lastAppliedCorrection = null
            navigateToScreen("main")
            morseDecoderHolder[0]?.isStrictMode = true
            appPreferences.resetToCalibratedBaseline(adaptiveThreshold)
            sessionLogger.startNewSession()
            decodedText = ""
            currentSymbols = ""
            updateUIState(AppState.READY_TYPING, "TESTING: Spell 'SOS' 15x")
        }
    }

    fun triggerBufferFlash() {
        flashJob?.cancel()
        isFlashing = true
        flashJob = coroutineScope.launch {
            delay(150L)
            isFlashing = false
            flashJob = null
        }
    }

    fun showTouchPreview(morseCode: String) {
        touchPreviewJob?.cancel()
        touchPreviewSymbols = morseCode
        touchPreviewJob = coroutineScope.launch {
            delay(TOUCH_PREVIEW_DURATION_MS)
            touchPreviewSymbols = ""
            touchPreviewJob = null
        }
    }

    fun dispatchDecodedToken(decodedChar: String, fromBlink: Boolean) {
        if (fromBlink) adaptiveThreshold.commitStagedBlinks()
        disarmClearConfirm()

        when (decodedChar) {
            "<BS>" -> {
                val (revertedText, didRevert) =
                    TextCorrector.revertLastCorrection(decodedText, lastAppliedCorrection)
                if (didRevert) {
                    val previous = lastAppliedCorrection
                    decodedText = revertedText
                    lastAppliedCorrection = null
                    typingStatusHint =
                        "Reverted: ${previous?.correctedToken} → ${previous?.originalToken}"
                } else {
                    if (decodedText.isNotEmpty()) decodedText = decodedText.dropLast(1)
                    lastAppliedCorrection = null
                }
                if (BoardPhraseHelper.activeDraftLine(decodedText).isEmpty()) {
                    hasPatientBlinkInActiveLine = false
                }
                Log.d("BlinkMorse", "BACKSPACE executed. Text is now: '$decodedText'")
            }
            "<SPEAK>" -> {
                if (currentScreen == "main" && !isTest1Active) {
                    val prep = BoardPhraseHelper.prepareSpeak(decodedText, textAssistLanguage, true)
                    
                    if (prep.spokenPhrase.isEmpty()) {
                        speakText("No text to speak", "BlinkMorseTTS", forcedLanguageTag = "en-US")
                    } else {
                        decodedText = prep.updatedBoardText
                        lastAppliedCorrection = prep.appliedCorrection
                        prep.appliedCorrection?.let {
                            typingStatusHint = "${it.originalToken} → ${it.correctedToken}"
                        }
                        speakText(prep.spokenPhrase, "BlinkMorseTTS")
                        
                        if (fromBlink) {
                            historyEntries = CommunicationHistoryStore.addSpoken(historyEntries, prep.spokenPhrase, System.currentTimeMillis())
                            CommunicationHistoryStore.save(context, historyEntries)
                        }
                        hasPatientBlinkInActiveLine = false
                    }
                } else {
                    lastAppliedCorrection = null
                    if (decodedText.isEmpty()) {
                        speakText("No text to speak", "BlinkMorseTTS", forcedLanguageTag = "en-US")
                    } else {
                        speakText(decodedText, "BlinkMorseTTS")
                    }
                }
            }
            "<CLEAR>" -> {
                if (!isTest1Active) {
                    val unspoken = BoardPhraseHelper.activeDraftLine(decodedText).trim()
                    if (unspoken.isNotEmpty() && hasPatientBlinkInActiveLine) {
                        historyEntries = CommunicationHistoryStore.addDraft(historyEntries, unspoken, System.currentTimeMillis())
                        CommunicationHistoryStore.save(context, historyEntries)
                    }
                }
                decodedText = ""
                lastAppliedCorrection = null
                hasPatientBlinkInActiveLine = false
                Log.d("BlinkMorse", "CLEAR executed. Board reset.")
            }
            "<MENU>" -> {
                navigateToScreen("menu")
                Log.d("BlinkMorse", "MENU opened via Morse command.")
            }
            "<HELP>" -> {
                navigateToScreen("help")
                Log.d("BlinkMorse", "HELP opened via Morse command.")
            }
            "<TEST1>" -> toggleTest1()
            "<DATALOGS>" -> showDataManagerBottomSheet(context)
            in QUICK_RESPONSE_ITEMS.map { it.command } -> {
                val qr = QUICK_RESPONSE_ITEMS.first { it.command == decodedChar }
                val spokenMsg = qr.description.removePrefix("Speak: ").removePrefix("EMERGENCY HELP NEEDED! (Auto-Speak)").trim().ifEmpty { "EMERGENCY HELP NEEDED!" }
                val label = qr.name
                
                if (!isTest1Active) {
                    decodedText = BoardPhraseHelper.appendQuickResponseTag(decodedText, "[$label]")
                } else {
                    decodedText += "[$label] "
                }
                lastAppliedCorrection = null
                
                if (fromBlink && !isTest1Active) {
                    historyEntries = CommunicationHistoryStore.addQuickResponse(
                        historyEntries, decodedChar, label, spokenMsg, System.currentTimeMillis()
                    )
                    CommunicationHistoryStore.save(context, historyEntries)
                }
                
                speakText(spokenMsg, "${label.replace(" ", "")}TTS", forcedLanguageTag = "en-US")
                hasPatientBlinkInActiveLine = false
            }
            "<TOGGLE_KEYPAD>" -> {
                keypadMode = if (keypadMode == KeypadMode.ABC) KeypadMode.NUMBERS else KeypadMode.ABC
                Log.d("BlinkMorse", "Keypad mode toggled via Morse command to: $keypadMode")
            }
            "<CLOSE>" -> {
                if (currentScreen in setOf("menu", "help", "shortcuts", "history")) {
                    navigateToScreen("main")
                    Log.d("BlinkMorse", "Modal closed via Morse command.")
                }
            }
            else -> {
                if (decodedChar == " " && currentScreen == "main" && !isTest1Active) {
                    val result = TextCorrector.processOnSpace(decodedText, textAssistLanguage)
                    decodedText = result.updatedText
                    lastAppliedCorrection = result.appliedCorrection
                    result.appliedCorrection?.let {
                        typingStatusHint = "${it.originalToken} → ${it.correctedToken}"
                    }
                } else {
                    decodedText += decodedChar
                    lastAppliedCorrection = null
                }
                if (fromBlink) hasPatientBlinkInActiveLine = true
            }
        }

        if (fromBlink) sessionLogger.attachDecodedChar(decodedChar)

        coroutineScope.launch(Dispatchers.Default) {
            when (decodedChar) {
                "<BS>" -> toneGenerator.startTone(ToneGenerator.TONE_CDMA_SOFT_ERROR_LITE, 200)
                "<SPEAK>" -> toneGenerator.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 200)
                "<MENU>", "<HELP>", "<CLOSE>", "<TEST1>", "<DATALOGS>", "<QUICK_SOS>",
                "<TOGGLE_KEYPAD>", "<YES>", "<NO>", "<REPOSITION>", "<PAIN>", "<WATER>",
                "<TEMP>", "<WAIT>", "<PRIVACY>", "<FAMILY>" ->
                    toneGenerator.startTone(ToneGenerator.TONE_CDMA_ABBR_ALERT, 200)
                else -> toneGenerator.startTone(ToneGenerator.TONE_PROP_ACK, 150)
            }
        }
    }

    fun handleCaregiverKeyTap(decodedToken: String, morseCode: String) {
        if (
            !TouchInputGuard.isTouchInputAllowed(touchInputEnabled, isTest1Active) ||
            !TouchInputGuard.isTouchTokenAllowedOnScreen(decodedToken, currentScreen)
        ) return

        morseDecoderHolder[0]?.clear()
        currentSymbols = ""
        adaptiveThreshold.clearStagedBlinks()
        isDecoderTimeoutPaused = false

        if (decodedToken == "<CLEAR>") {
            val (nextState, outcome) = TouchInputGuard.handleClearTap(
                decodedText,
                clearConfirmState,
                System.currentTimeMillis(),
            )
            disarmClearConfirm()
            clearConfirmState = nextState
            showTouchPreview(morseCode)
            triggerBufferFlash()

            when (outcome) {
                ClearTapOutcome.BOARD_EMPTY -> typingStatusHint = "Board is already empty"
                ClearTapOutcome.ARMED -> {
                    clearConfirmJob = coroutineScope.launch {
                        delay(CLEAR_CONFIRM_WINDOW_MS)
                        if (clearConfirmState == nextState) disarmClearConfirm()
                    }
                    typingStatusHint = CLEAR_CONFIRM_HINT
                }
                ClearTapOutcome.CONFIRMED_CLEAR -> {
                    clearConfirmJob = null
                    dispatchDecodedToken("<CLEAR>", fromBlink = false)
                    typingStatusHint = "Board cleared"
                }
            }
            return
        }

        disarmClearConfirm()
        showTouchPreview(morseCode)
        triggerBufferFlash()
        dispatchDecodedToken(decodedToken, fromBlink = false)
    }

    val morseDecoder = remember {
        MorseDecoder(
            coroutineScope = coroutineScope,
            onSymbolUpdated = { currentSymbols = it },
            onAbort = {
                adaptiveThreshold.clearStagedBlinks()
                coroutineScope.launch(Dispatchers.Default) {
                    toneGenerator.startTone(ToneGenerator.TONE_CDMA_ABBR_ALERT, 300) // Distinct error tone
                }
                Log.d("BlinkMorse", "Panic flutter detected! Aborting character.")
            }
        ) { decodedChar, seq, isError ->
            if (isTest1Active && currentScreen == "main") {
                // STRICT EVALUATION MODE
                lastAppliedCorrection = null
                if (isError) {
                    adaptiveThreshold.clearStagedBlinks()
                    coroutineScope.launch(Dispatchers.Default) {
                        toneGenerator.startTone(ToneGenerator.TONE_CDMA_ABBR_ALERT, 300)
                    }
                } else {
                    adaptiveThreshold.commitStagedBlinks()
                    coroutineScope.launch(Dispatchers.Default) {
                        toneGenerator.startTone(ToneGenerator.TONE_PROP_ACK, 150)
                    }
                }
                
                decodedText += decodedChar
                sessionLogger.attachDecodedChar(decodedChar)

                // Auto-finish Test 1 using the strict length limit
                if (decodedText.length >= TEST_1_TARGET_LENGTH) {
                    val endTime = android.os.SystemClock.uptimeMillis()
                    coroutineScope.launch(Dispatchers.Main) {
                        toneGenerator.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 500)
                        
                        val fileName = sessionLogger.exportTest1Session(
                            context = context,
                            testMode = "ADAPTIVE",
                            targetString = TEST_1_TARGET_STRING,
                            decodedString = decodedText,
                            testEndTimeMs = endTime,
                            finalThresholdMs = adaptiveThreshold.threshold
                        )
                        if (fileName != null) {
                            Toast.makeText(context, "Saved as $fileName", Toast.LENGTH_LONG).show()
                        }
                        isTest1Active = false
                        morseDecoderHolder[0]?.isStrictMode = false
                        updateUIState(AppState.READY_TYPING, "Typing Mode")
                    }
                }
            } else {
                // NORMAL TYPING & OVERLAY MODE
                if (decodedChar.isNotEmpty() && !isError) {
                    // Defense-in-depth: validate that decoded command is permitted on the active screen
                    val isCommandAllowed = when {
                        currentScreen == "shortcuts" || currentScreen == "history" ->
                            decodedChar in setOf("<CLOSE>", "<MENU>", "<HELP>")
                        decodedChar in MorseDecoder.QUICK_RESPONSE_COMMANDS -> currentScreen == "help"
                        decodedChar in MorseDecoder.MENU_ONLY_COMMANDS -> currentScreen == "menu"
                        decodedChar == "<CLOSE>" -> currentScreen in setOf("menu", "help", "shortcuts", "history")
                        decodedChar == "<MENU>" || decodedChar == "<HELP>" ->
                            currentScreen != "intro"
                        else -> currentScreen == "main"
                    }

                    if (!isCommandAllowed) {
                        adaptiveThreshold.clearStagedBlinks()
                        coroutineScope.launch(Dispatchers.Default) {
                            toneGenerator.startTone(ToneGenerator.TONE_PROP_NACK, 150)
                        }
                        Log.d("BlinkMorse", "Blocked '$decodedChar' on screen '$currentScreen'.")
                    } else {
                        dispatchDecodedToken(decodedChar, fromBlink = true)
                    }
                } else {
                    // Empty string means strict match failed (invalid sequence)
                    adaptiveThreshold.clearStagedBlinks()
                    coroutineScope.launch(Dispatchers.Default) {
                        toneGenerator.startTone(ToneGenerator.TONE_PROP_NACK, 150)
                    }
                }
            }
        }
    }.apply {
        this.characterGapMs = characterGapMs
        this.decoderMode = when (currentScreen) {
            "help" -> DecoderMode.QUICK_RESPONSE
            "menu" -> DecoderMode.MENU
            "shortcuts" -> DecoderMode.SHORTCUTS
            else -> DecoderMode.MAIN
        }
    }
    morseDecoderHolder[0] = morseDecoder

    val detector = remember {
        FaceLandmarkDetector(
            context = context,
            listener = object : FaceLandmarkDetector.Listener {
                override fun onResults(
                    result: FaceLandmarkerResult,
                    isFaceDetected: Boolean,
                    ear: Float?
                ) {
                    var wasClosed = false
                    var frameBlinkResult: BlinkDetector.BlinkResult? = null
                    synchronized(blinkDetectorLock) {
                        wasClosed = blinkDetector.isClosed
                        frameBlinkResult = if (isFaceDetected && ear != null) {
                            blinkDetector.update(ear)
                        } else {
                            blinkDetector.reset()
                            if (wasClosed) {
                                BlinkDetector.BlinkResult(
                                    isClosed = false,
                                    blinkStarted = false,
                                    blinkEnded = false,
                                    durationMs = null,
                                )
                            } else null
                        }
                    }
                    val previousFaceDetected = lastFrameFaceDetected.getAndSet(isFaceDetected)
                    val blinkResultForFrame = frameBlinkResult
                    if (!FrameDispatchGuard.shouldDispatchToMain(
                            previousFaceDetected,
                            isFaceDetected,
                            wasClosed,
                            blinkResultForFrame,
                        )
                    ) {
                        return
                    }

                    coroutineScope.launch(Dispatchers.Main) {
                        if (faceDetectedState != isFaceDetected) {
                            faceDetectedState = isFaceDetected
                        }

                        if (isFaceDetected && blinkResultForFrame != null) {
                            val blinkResult = blinkResultForFrame

                            if (blinkResult.blinkStarted) {
                                calibrationHoldStage = CalibrationHoldStage.NONE
                                calibrationHoldLabel = ""
                                typingHoldStage = TypingHoldStage.NONE
                                typingHoldLabel = ""
                                isDecoderTimeoutPaused = false
                            }

                            // Live eyes-closed guidance:
                            // Calibration:
                            // - 0..189 ms: silent dead-zone (involuntary blinks pass silently)
                            // - >=350 ms during CALIBRATING_LONG: deep low tone locks in a valid dash
                            // - >2000 ms during calibration: descending chime + hands-free undo of last sample
                            // Main Workspace (READY_TYPING):
                            // - 0..189 ms: silent dead-zone (decoder timeout untouched)
                            // - >=190 ms: pause decoder timeout so held blinks/undos never prematurely decode
                            // - >=adaptiveThreshold.threshold: warm deep 392 Hz tone locks in a Dash mid-hold
                            // - >2000 ms: descending chime + hands-free undo of last buffered symbol (or rest cancel)
                            val holdMs = blinkResult.currentHoldDurationMs
                            if (blinkResult.isClosed && holdMs != null) {
                                if (appState == AppState.CALIBRATING_SHORT || appState == AppState.CALIBRATING_LONG) {
                                    val (nextStage, holdEvent) = CalibrationGuard.evaluateHoldStage(
                                        appState = appState,
                                        holdDurationMs = holdMs,
                                        currentStage = calibrationHoldStage
                                    )
                                    calibrationHoldStage = nextStage

                                    when (holdEvent) {
                                        CalibrationHoldEvent.LOCKED_LONG -> {
                                            calibrationAudioFeedback.playLongLock()
                                            calibrationHoldLabel = "DASH LOCKED — OPEN EYES"
                                        }
                                        CalibrationHoldEvent.TRIGGER_UNDO -> {
                                            calibrationAudioFeedback.playUndoChime()
                                            if (appState == AppState.CALIBRATING_SHORT) {
                                                val removed = adaptiveThreshold.popLastShortSample()
                                                if (removed != null) {
                                                    shortCalibCount = (shortCalibCount - 1).coerceAtLeast(0)
                                                    if (currentSymbols.isNotEmpty()) {
                                                        currentSymbols = currentSymbols.dropLast(1)
                                                    }
                                                    if (shortSampleDurations.isNotEmpty()) {
                                                        shortSampleDurations = shortSampleDurations.dropLast(1)
                                                    }
                                                    calibrationHoldLabel = "UNDID LAST SHORT (${removed.toLong()}ms)"
                                                    calibrationStatusHint = "Undid short blink (${removed.toLong()}ms)"
                                                    updateUIState(
                                                        AppState.CALIBRATING_SHORT,
                                                        "Perform $CALIBRATION_BLINK_TARGET short blinks (dots) [$shortCalibCount/$CALIBRATION_BLINK_TARGET]"
                                                    )
                                                    Log.d("BlinkMorse", "Hands-free undo popped short sample: ${removed.toLong()} ms")
                                                } else {
                                                    calibrationHoldLabel = "REST HOLD — NOTHING TO UNDO"
                                                    calibrationStatusHint = "Rest hold — no short blinks to undo"
                                                }
                                            } else if (appState == AppState.CALIBRATING_LONG) {
                                                val removed = adaptiveThreshold.popLastLongSample()
                                                if (removed != null) {
                                                    longCalibCount = (longCalibCount - 1).coerceAtLeast(0)
                                                    if (currentSymbols.isNotEmpty()) {
                                                        currentSymbols = currentSymbols.dropLast(1)
                                                    }
                                                    if (longSampleDurations.isNotEmpty()) {
                                                        longSampleDurations = longSampleDurations.dropLast(1)
                                                    }
                                                    calibrationHoldLabel = "UNDID LAST LONG (${removed.toLong()}ms)"
                                                    calibrationStatusHint = "Undid long blink (${removed.toLong()}ms)"
                                                    updateUIState(
                                                        AppState.CALIBRATING_LONG,
                                                        "Now perform $CALIBRATION_BLINK_TARGET long blinks (dashes) [$longCalibCount/$CALIBRATION_BLINK_TARGET]"
                                                    )
                                                    Log.d("BlinkMorse", "Hands-free undo popped long sample: ${removed.toLong()} ms")
                                                } else {
                                                    calibrationHoldLabel = "REST HOLD — NOTHING TO UNDO"
                                                    calibrationStatusHint = "Rest hold — no long blinks to undo"
                                                }
                                            }
                                        }
                                        CalibrationHoldEvent.NONE -> Unit
                                    }
                                } else if (appState == AppState.READY_TYPING) {
                                    val (nextStage, holdEvent) = TypingGuard.evaluateHoldStage(
                                        holdDurationMs = holdMs,
                                        dashThresholdMs = adaptiveThreshold.threshold,
                                        currentStage = typingHoldStage
                                    )
                                    typingHoldStage = nextStage

                                    // Pause character timeout once hold clears involuntary dead-zone
                                    if (nextStage != TypingHoldStage.NONE && !isDecoderTimeoutPaused) {
                                        isDecoderTimeoutPaused = true
                                        morseDecoder.pauseTimeout()
                                    }

                                    when (holdEvent) {
                                        TypingHoldEvent.LOCKED_DASH -> {
                                            clearTouchPreview()
                                            calibrationAudioFeedback.playLongLock()
                                            typingHoldLabel = "DASH LOCKED — OPEN EYES"
                                        }
                                        TypingHoldEvent.TRIGGER_UNDO_OR_CANCEL -> {
                                            calibrationAudioFeedback.playUndoChime()
                                            if (!isTest1Active && morseDecoder.currentSequence.isNotEmpty()) {
                                                val removed = morseDecoder.popLastSymbol(restartTimeout = false)
                                                adaptiveThreshold.popLastStagedBlink()
                                                val symbolLabel = if (removed == "-") "DASH (-)" else "DOT (.)"
                                                typingHoldLabel = "UNDID LAST $symbolLabel"
                                                typingStatusHint = "Undid $symbolLabel"
                                                Log.d("BlinkMorse", "Hands-free undo popped buffered symbol: $removed")
                                            } else {
                                                typingHoldLabel = "CANCELLED / REST HOLD"
                                                typingStatusHint = "Cancelled / Rest hold"
                                                Log.d("BlinkMorse", "Hold >2s cancelled current blink in workspace.")
                                            }
                                        }
                                        TypingHoldEvent.ENTERED_DELIBERATE_HOLD -> clearTouchPreview()
                                        TypingHoldEvent.NONE -> Unit
                                    }
                                }
                            }

                            if (blinkResult.blinkEnded && blinkResult.durationMs != null) {
                                val duration = blinkResult.durationMs

                                when (appState) {
                                    AppState.CALIBRATING_SHORT -> {
                                        when (CalibrationGuard.classifyCalibrationRelease(appState, duration)) {
                                            CalibrationReleaseOutcome.IGNORED_DEAD_ZONE -> {
                                                // Involuntary blink (<190 ms): pass silently with no sound or sample
                                                Log.d(
                                                    "BlinkMorse",
                                                    "Ignored involuntary blink in dead-zone during short calibration: $duration ms"
                                                )
                                            }
                                            CalibrationReleaseOutcome.ACCEPTED_SHORT -> {
                                                lastBlinkDuration = duration
                                                adaptiveThreshold.seedShortSample(duration.toFloat())
                                                shortCalibCount++
                                                shortSampleDurations = shortSampleDurations + duration
                                                currentSymbols += "." // Accumulate short blinks in live buffer
                                                calibrationStatusHint = ""
                                                sessionLogger.logBlink(
                                                    durationMs = duration,
                                                    shortCenter = adaptiveThreshold.shortCenter,
                                                    longCenter = adaptiveThreshold.longCenter,
                                                    threshold = adaptiveThreshold.threshold,
                                                    symbol = ".",
                                                    adaptation = "calibration_short"
                                                )
                                                calibrationAudioFeedback.playShortConfirm()
                                                updateUIState(AppState.CALIBRATING_SHORT, "Perform $CALIBRATION_BLINK_TARGET short blinks (dots) [$shortCalibCount/$CALIBRATION_BLINK_TARGET]")

                                                // Trigger Visual Flash
                                                isFlashing = true
                                                coroutineScope.launch {
                                                    delay(150)
                                                    isFlashing = false
                                                }

                                                if (shortCalibCount >= CALIBRATION_BLINK_TARGET) {
                                                    currentSymbols = "" // Clear for next phase
                                                    calibrationStatusHint = ""
                                                    updateUIState(AppState.CALIBRATING_LONG, "Now perform $CALIBRATION_BLINK_TARGET long blinks (dashes) [0/$CALIBRATION_BLINK_TARGET]")
                                                }
                                            }
                                            CalibrationReleaseOutcome.REJECTED_TOO_LONG_FOR_SHORT -> {
                                                lastBlinkDuration = duration
                                                // Too long for a short blink! Reject & warn
                                                calibrationAudioFeedback.playRejectWarning()
                                                calibrationStatusHint = "Too long for dot (${duration}ms) — blink quicker"
                                                Log.d("BlinkMorse", "Rejected blink during short calibration: duration $duration ms >= ${CalibrationGuard.LONG_BLINK_THRESHOLD_MS} ms")
                                            }
                                            else -> Unit
                                        }
                                    }
                                    AppState.CALIBRATING_LONG -> {
                                        when (CalibrationGuard.classifyCalibrationRelease(appState, duration)) {
                                            CalibrationReleaseOutcome.IGNORED_DEAD_ZONE -> {
                                                // Involuntary blink (<190 ms): pass silently with no sound or sample
                                                Log.d(
                                                    "BlinkMorse",
                                                    "Ignored involuntary blink in dead-zone during long calibration: $duration ms"
                                                )
                                            }
                                            CalibrationReleaseOutcome.ACCEPTED_LONG -> {
                                                lastBlinkDuration = duration
                                                adaptiveThreshold.seedLongSample(duration.toFloat())
                                                longCalibCount++
                                                longSampleDurations = longSampleDurations + duration
                                                currentSymbols += "-" // Accumulate long blinks in live buffer
                                                calibrationStatusHint = ""
                                                sessionLogger.logBlink(
                                                    durationMs = duration,
                                                    shortCenter = adaptiveThreshold.shortCenter,
                                                    longCenter = adaptiveThreshold.longCenter,
                                                    threshold = adaptiveThreshold.threshold,
                                                    symbol = "-",
                                                    adaptation = "calibration_long"
                                                )
                                                // Mid-hold lock tone already fired at >=350 ms; play fallback only if frame drop skipped it
                                                if (calibrationHoldStage != CalibrationHoldStage.LONG_LOCKED) {
                                                    calibrationAudioFeedback.playLongLock()
                                                }
                                                updateUIState(AppState.CALIBRATING_LONG, "Now perform $CALIBRATION_BLINK_TARGET long blinks (dashes) [$longCalibCount/$CALIBRATION_BLINK_TARGET]")

                                                // Trigger Visual Flash
                                                isFlashing = true
                                                coroutineScope.launch {
                                                    delay(150)
                                                    isFlashing = false
                                                }

                                                if (longCalibCount >= CALIBRATION_BLINK_TARGET) {
                                                    currentSymbols = "" // Clear for typing phase
                                                    calibrationStatusHint = ""
                                                    if (adaptiveThreshold.hasValidCalibration()) {
                                                        appPreferences.saveCalibration(adaptiveThreshold)
                                                        hasSavedCalibration = true
                                                        thresholdInfo = String.format(
                                                            Locale.US,
                                                            "Threshold: %.0f ms | Short: %.0f ms | Long: %.0f ms",
                                                            adaptiveThreshold.threshold,
                                                            adaptiveThreshold.shortCenter,
                                                            adaptiveThreshold.longCenter
                                                        )
                                                        val prompt = if (isTest1Active) "TEST 1: Spell 'SOS' 15x (No spaces)" else "Typing Mode"
                                                        updateUIState(AppState.READY_TYPING, prompt)
                                                        coroutineScope.launch(Dispatchers.Default) {
                                                            toneGenerator.startTone(ToneGenerator.TONE_CDMA_ABBR_ALERT, 300)
                                                        }
                                                    } else {
                                                        updateUIState(AppState.CALIBRATION_FAILED, "Calibration Failed: Blinks not distinct enough. Please Recalibrate.")
                                                        coroutineScope.launch(Dispatchers.Default) {
                                                            toneGenerator.startTone(ToneGenerator.TONE_PROP_NACK, 300)
                                                        }
                                                    }
                                                }
                                            }
                                            CalibrationReleaseOutcome.REJECTED_TOO_SHORT_FOR_LONG -> {
                                                lastBlinkDuration = duration
                                                // Too short for a long blink (190-349 ms)! Reject & warn
                                                calibrationAudioFeedback.playRejectWarning()
                                                calibrationStatusHint = "Too short for dash (${duration}ms) — hold until low tone"
                                                Log.d("BlinkMorse", "Rejected blink during long calibration: duration $duration ms < ${CalibrationGuard.LONG_BLINK_THRESHOLD_MS} ms")
                                            }
                                            else -> Unit
                                        }
                                    }
                                    AppState.CALIBRATION_FAILED -> {
                                        // Block further blinks until user resets
                                    }
                                    AppState.READY_TYPING -> {
                                        when (TypingGuard.classifyRelease(duration, adaptiveThreshold.threshold)) {
                                            TypingReleaseOutcome.IGNORED_DEAD_ZONE -> {
                                                // Involuntary blink (<190 ms): pass silently with no sound, flash, or symbol
                                                Log.d(
                                                    "BlinkMorse",
                                                    "Ignored involuntary blink in dead-zone during typing: $duration ms"
                                                )
                                            }
                                            TypingReleaseOutcome.ACCEPTED_DOT,
                                            TypingReleaseOutcome.ACCEPTED_DASH -> {
                                                lastBlinkDuration = duration
                                                clearTouchPreview()
                                                disarmClearConfirm()
                                                val symbol = adaptiveThreshold.classifyAndAdapt(duration)
                                                val seqToLog = morseDecoder.currentSequence + symbol

                                                isDecoderTimeoutPaused = false
                                                val symbolAccepted = morseDecoder.addSymbol(symbol)

                                                sessionLogger.logBlink(
                                                    charAttemptIndex = decodedText.length + 1,
                                                    targetChar = if (isTest1Active && decodedText.length < TEST_1_TARGET_STRING.length) TEST_1_TARGET_STRING[decodedText.length] else '?',
                                                    durationMs = duration,
                                                    shortCenter = adaptiveThreshold.shortCenter,
                                                    longCenter = adaptiveThreshold.longCenter,
                                                    threshold = adaptiveThreshold.threshold,
                                                    characterGapMs = characterGapMs,
                                                    symbol = symbol,
                                                    adaptation = adaptiveThreshold.lastAdaptation,
                                                    stagedSequence = seqToLog
                                                )

                                                if (!symbolAccepted) {
                                                    // Standard Mode: 7-blink abort wipes staging.
                                                    // (Strict Mode never enters here because it returns true)
                                                    adaptiveThreshold.clearStagedBlinks()
                                                } else {
                                                    // Ballistic dot confirms on eye-open (880 Hz).
                                                    // Dash already cued mid-hold (392 Hz); fallback fires only if frame drop skipped it.
                                                    if (symbol == ".") {
                                                        calibrationAudioFeedback.playShortConfirm()
                                                    } else if (symbol == "-" && typingHoldStage < TypingHoldStage.DASH_LOCKED) {
                                                        calibrationAudioFeedback.playLongLock()
                                                    }

                                                    // Trigger Visual Flash
                                                    isFlashing = true
                                                    coroutineScope.launch {
                                                        delay(150)
                                                        isFlashing = false
                                                    }
                                                }

                                                thresholdInfo = String.format(
                                                    Locale.US,
                                                    "Threshold: %.0f ms | Short: %.0f ms | Long: %.0f ms",
                                                    adaptiveThreshold.threshold,
                                                    adaptiveThreshold.shortCenter,
                                                    adaptiveThreshold.longCenter
                                                )
                                            }
                                            TypingReleaseOutcome.IGNORED_OUT_OF_RANGE -> Unit
                                        }
                                    }
                                }
                            }

                            if (!blinkResult.isClosed) {
                                if (isDecoderTimeoutPaused) {
                                    isDecoderTimeoutPaused = false
                                    morseDecoder.resumeTimeout()
                                }
                                calibrationHoldStage = CalibrationHoldStage.NONE
                                calibrationHoldLabel = ""
                                typingHoldStage = TypingHoldStage.NONE
                                typingHoldLabel = ""
                            }
                        } else {
                            if (isDecoderTimeoutPaused) {
                                isDecoderTimeoutPaused = false
                                morseDecoder.resumeTimeout()
                            }
                            calibrationHoldStage = CalibrationHoldStage.NONE
                            calibrationHoldLabel = ""
                            typingHoldStage = TypingHoldStage.NONE
                            typingHoldLabel = ""
                        }
                    }
                }

                override fun onError(error: String) {
                    coroutineScope.launch(Dispatchers.Main) {
                        Log.e("BlinkMorse", "Detector error: $error")
                    }
                }
            }
        )
    }

    DisposableEffect(lifecycleOwner) {
        onDispose {
            detector.clear()
            cameraExecutor.shutdown()
            morseDecoder.clear()
            toneGenerator.release()
            calibrationAudioFeedback.release()
        }
    }

    val cameraViewComposable: @Composable () -> Unit = {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PreviewView(ctx).apply {
                    keepScreenOn = true
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                    
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                    cameraProviderFuture.addListener({
                        val cameraProvider = cameraProviderFuture.get()

                        val preview = Preview.Builder().build().also {
                            it.surfaceProvider = surfaceProvider
                        }

                        val resolutionSelector = androidx.camera.core.resolutionselector.ResolutionSelector.Builder()
                            .setResolutionStrategy(
                                androidx.camera.core.resolutionselector.ResolutionStrategy(
                                    android.util.Size(480, 640),
                                    androidx.camera.core.resolutionselector.ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                                )
                            )
                            .build()

                        val imageAnalysis = ImageAnalysis.Builder()
                            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                            .setResolutionSelector(resolutionSelector)
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()

                        var lastFpsTime = System.currentTimeMillis()
                        var frameCount = 0

                        imageAnalysis.setAnalyzer(cameraExecutor) { imageProxy ->
                            frameCount++
                            val now = System.currentTimeMillis()
                            if (now - lastFpsTime >= 1000) {
                                val fps = frameCount
                                if (isMenuVisible.get()) {
                                    coroutineScope.launch(Dispatchers.Main) {
                                        if (isMenuVisible.get()) currentFps = fps
                                    }
                                }
                                frameCount = 0
                                lastFpsTime = now
                            }
                            detector.detectLiveStream(imageProxy)
                        }

                        val cameraSelector = CameraSelector.Builder()
                            .requireLensFacing(CameraSelector.LENS_FACING_FRONT)
                            .build()

                        try {
                            cameraProvider.unbindAll()
                            boundCamera = cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                cameraSelector,
                                preview,
                                imageAnalysis
                            )
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }, ContextCompat.getMainExecutor(ctx))
                }
            }
        )
    }

    LaunchedEffect(shortCalibCount, longCalibCount, currentScreen, isTest1Active, appState) {
        syncDecoderForScreen(currentScreen)
        if (currentScreen == "intro" && shortCalibCount >= CALIBRATION_BLINK_TARGET && longCalibCount >= CALIBRATION_BLINK_TARGET && appState == AppState.READY_TYPING) {
            delay(800)
            navigateToScreen("main")
        }
    }

    if (currentScreen == "intro") {
        val isLongPhase = appState == AppState.CALIBRATING_LONG
        IntroPanelScreen(
            shortCount = shortCalibCount,
            longCount = longCalibCount,
            currentBuffer = currentSymbols,
            promptMessage = promptMessage,
            isFlashing = isFlashing,
            faceDetectedState = faceDetectedState,
            cameraView = cameraViewComposable,
            canSkip = hasSavedCalibration,
            sampleDurationsMs = if (isLongPhase) longSampleDurations else shortSampleDurations,
            statusHint = calibrationStatusHint,
            holdFeedbackLabel = calibrationHoldLabel,
            isLongPhase = isLongPhase,
            onNavigateToMain = { 
                if (shortCalibCount < CALIBRATION_BLINK_TARGET || longCalibCount < CALIBRATION_BLINK_TARGET) {
                    if (appPreferences.loadCalibration(adaptiveThreshold)) {
                        appState = AppState.READY_TYPING
                        promptMessage = if (isTest1Active) "TEST 1: Spell 'SOS' 15x (No spaces)" else "Typing Mode"
                        navigateToScreen("main")
                    }
                } else {
                    appState = AppState.READY_TYPING
                    promptMessage = if (isTest1Active) "TESTING: Spell 'SOS' 15x" else "Typing Mode"
                    navigateToScreen("main")
                }
            }
        )
    }
    
    // Always render MainPanelScreen in the background if we are not in 'intro' mode
    if (currentScreen == "main" || currentScreen == "menu" || currentScreen == "help" || currentScreen == "shortcuts" || currentScreen == "history") {
        MainPanelScreen(
            displayedSymbols = TouchInputGuard.resolveDisplayedSymbols(currentSymbols, touchPreviewSymbols),
            decodedText = decodedText,
            faceDetectedState = faceDetectedState,
            isTest1Active = isTest1Active,
            lastBlinkDuration = lastBlinkDuration,
            thresholdInfo = thresholdInfo,
            keypadMode = keypadMode,
            onModeChange = { keypadMode = it },
            isFlashing = isFlashing,
            holdFeedbackLabel = typingHoldLabel,
            statusHint = typingStatusHint,
            showCameraPreview = showCameraPreview,
            touchInputEnabled = TouchInputGuard.isTouchInputAllowed(touchInputEnabled, isTest1Active) &&
                currentScreen == "main",
            isClearConfirmArmed = clearConfirmState.armedAtMs != null,
            onGridKeyTap = { token, morse -> handleCaregiverKeyTap(token, morse) },
            cameraView = cameraViewComposable,
            onNavigateToHelp = { navigateToScreen("help") },
            onNavigateToMenu = { navigateToScreen("menu") }
        )
    }

    // Overlay modales
    if (currentScreen == "menu") {
        MenuPanelScreen(
            currentSymbols = currentSymbols,
            isTest1Active = isTest1Active,
            characterGapMs = characterGapMs,
            showCameraPreview = showCameraPreview,
            touchInputEnabled = touchInputEnabled,
            textAssistLanguage = textAssistLanguage,
            thresholdInfo = thresholdInfo,
            lastAdaptation = adaptiveThreshold.lastAdaptation,
            currentFps = currentFps,
            onToggleCameraPreview = {
                showCameraPreview = !showCameraPreview
                appPreferences.showCameraPreview = showCameraPreview
            },
            onToggleTouchInput = {
                touchInputEnabled = !touchInputEnabled
                appPreferences.touchInputEnabled = touchInputEnabled
                if (!touchInputEnabled) {
                    clearTouchPreview()
                    disarmClearConfirm()
                }
            },
            onCharacterGapChange = { newGap ->
                characterGapMs = newGap
                morseDecoder.characterGapMs = newGap
                appPreferences.characterGapMs = newGap
            },
            onTextAssistLanguageChange = { language ->
                textAssistLanguage = language
                appPreferences.textAssistLanguage = language
            },
            onHistoryClick = { navigateToScreen("history") },
            onShortcutsGuideClick = { navigateToScreen("shortcuts") },
            onTest1Click = {
                toggleTest1()
            },
            onDataManagerClick = { showDataManagerBottomSheet(context) },
            onRecalibrateClick = {
                clearTouchPreview()
                disarmClearConfirm()
                isTest1Active = false
                morseDecoder.isStrictMode = false
                appPreferences.clearCalibrationPreservingSettings()
                hasSavedCalibration = false
                adaptiveThreshold.reset()
                shortCalibCount = 0
                longCalibCount = 0
                shortSampleDurations = emptyList()
                longSampleDurations = emptyList()
                calibrationHoldStage = CalibrationHoldStage.NONE
                calibrationStatusHint = ""
                calibrationHoldLabel = ""
                typingHoldStage = TypingHoldStage.NONE
                typingHoldLabel = ""
                typingStatusHint = ""
                isDecoderTimeoutPaused = false
                currentSymbols = ""
                thresholdInfo = "Threshold: --- | Short: --- | Long: ---"
                updateUIState(AppState.CALIBRATING_SHORT, "Perform $CALIBRATION_BLINK_TARGET short blinks (dots) [0/$CALIBRATION_BLINK_TARGET]")
                decodedText = ""
                lastAppliedCorrection = null
                morseDecoder.clear()
                navigateToScreen("intro")
            },
            onClose = { navigateToScreen("main") }
        )
    } else if (currentScreen == "help") {
        HelpPanelScreen(
            displayedSymbols = TouchInputGuard.resolveDisplayedSymbols(currentSymbols, touchPreviewSymbols),
            touchInputEnabled = TouchInputGuard.isTouchInputAllowed(touchInputEnabled, isTest1Active) &&
                currentScreen == "help",
            onQuickResponseTap = { command, morse -> handleCaregiverKeyTap(command, morse) },
            onClose = { navigateToScreen("main") },
            onOpenShortcuts = { navigateToScreen("shortcuts") },
        )
    } else if (currentScreen == "shortcuts") {
        ShortcutsPanelScreen(
            currentSymbols = currentSymbols,
            textAssistLanguage = textAssistLanguage,
            onClose = { navigateToScreen("main") },
        )
    } else if (currentScreen == "history") {
        HistoryPanelScreen(
            currentSymbols = currentSymbols,
            historyEntries = historyEntries,
            onClose = { navigateToScreen("main") },
            onSpeakClick = { entry ->
                val tag = if (entry.kind == HistoryEntryKind.QUICK_RESPONSE || entry.kind == HistoryEntryKind.URGENT) "en-US" 
                          else TextCorrector.resolveTtsLanguageTag(textAssistLanguage, entry.spokenText)
                speakText(entry.spokenText, "ReplayTTS", forcedLanguageTag = tag)
            },
            onDeleteEntry = { entry ->
                historyEntries = historyEntries.filter { it.id != entry.id }
                CommunicationHistoryStore.save(context, historyEntries)
            },
            onClearAll = {
                historyEntries = emptyList()
                CommunicationHistoryStore.save(context, historyEntries)
            }
        )
    }
}
