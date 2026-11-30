package com.example.blinkmorse

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun MainPanelScreen(
    displayedSymbols: String,
    decodedText: String,
    faceDetectedState: Boolean?,
    isTest1Active: Boolean,
    lastBlinkDuration: Long? = null,
    thresholdInfo: String = "",
    keypadMode: KeypadMode = KeypadMode.ABC,
    onModeChange: (KeypadMode) -> Unit = {},
    isFlashing: Boolean = false,
    holdFeedbackLabel: String = "",
    statusHint: String = "",
    showCameraPreview: Boolean = false,
    touchInputEnabled: Boolean = false,
    isClearConfirmArmed: Boolean = false,
    onGridKeyTap: (token: String, morseCode: String) -> Unit = { _, _ -> },
    cameraView: @Composable () -> Unit = {},
    onNavigateToHelp: () -> Unit,
    onNavigateToMenu: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolarBg)
            .windowInsetsPadding(WindowInsets.systemBars)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Top Section: Display Board
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.35f)
                .clip(RoundedCornerShape(20.dp))
                .background(SolarDisplayBg)
                .drawCyberGrid()
                .border(1.5.dp, SolarLine, RoundedCornerShape(20.dp))
                .padding(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .then(
                        if (showCameraPreview) {
                            Modifier
                                .padding(2.dp)
                                .size(width = 76.dp, height = 96.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(SolarKeyBg)
                                .border(1.dp, SolarLine, RoundedCornerShape(12.dp))
                        } else {
                            Modifier.size(1.dp).alpha(0f)
                        }
                    ),
            ) {
                cameraView()
            }

            // Top Left: Live Hold / Undo Feedback Pill
            if (holdFeedbackLabel.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .align(if (showCameraPreview) Alignment.TopCenter else Alignment.TopStart)
                        .then(if (showCameraPreview) Modifier.padding(start = 84.dp, end = 140.dp) else Modifier)
                        .clip(RoundedCornerShape(10.dp))
                        .background(SolarAccent.copy(alpha = 0.18f))
                        .border(1.dp, SolarAccent, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = holdFeedbackLabel,
                        color = SolarAccent,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 0.6.sp,
                        maxLines = if (showCameraPreview) 1 else Int.MAX_VALUE,
                        overflow = if (showCameraPreview) TextOverflow.Ellipsis else TextOverflow.Clip,
                    )
                }
            } else if (statusHint.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .align(if (showCameraPreview) Alignment.TopCenter else Alignment.TopStart)
                        .then(if (showCameraPreview) Modifier.padding(start = 84.dp, end = 140.dp) else Modifier)
                        .clip(RoundedCornerShape(10.dp))
                        .background(SolarKeyBg)
                        .border(1.dp, SolarLine, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = statusHint,
                        color = SolarMuted,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        maxLines = if (showCameraPreview) 1 else Int.MAX_VALUE,
                        overflow = if (showCameraPreview) TextOverflow.Ellipsis else TextOverflow.Clip,
                    )
                }
            }

            // Top Right: Help & Menu Buttons
            Row(
                modifier = Modifier.align(Alignment.TopEnd),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(SolarKeyBg)
                        .border(1.dp, SolarLine, RoundedCornerShape(16.dp))
                        .clickable { onNavigateToHelp() }
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("?", color = SolarInk, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(2.dp))
                    MorseVisualizer(morseCode = "..-..", dotColor = SolarAccent2, dashColor = SolarAccent)
                }
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(SolarKeyBg)
                        .border(1.dp, SolarLine, RoundedCornerShape(16.dp))
                        .clickable { onNavigateToMenu() }
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("MENU", color = SolarInk, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(2.dp))
                    MorseVisualizer(morseCode = "---.-", dotColor = SolarAccent2, dashColor = SolarAccent)
                }
            }

            // Center: Decoded Text (AutoScalingText)
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .padding(start = if (showCameraPreview) 84.dp else 0.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (isTest1Active) {
                    val attemptCount = decodedText.length
                    val promptText = "TESTING [Rep ${(attemptCount / 3) + 1}/15 | Char ${attemptCount + 1}/45]"
                    
                    Text(
                        text = promptText,
                        color = SolarMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )

                    val annotatedString = buildAnnotatedString {
                        val visualTarget = "SOS SOS SOS SOS SOS SOS SOS SOS SOS SOS SOS SOS SOS SOS SOS"
                        var decodedIndex = 0

                        for (i in visualTarget.indices) {
                            val targetChar = visualTarget[i]
                            
                            if (targetChar == ' ') {
                                withStyle(style = SpanStyle(color = SolarMuted)) { append(" ") }
                            } else {
                                if (decodedIndex < decodedText.length) {
                                    val decodedChar = decodedText[decodedIndex]
                                    if (decodedChar == targetChar) {
                                        withStyle(style = SpanStyle(color = SolarAccent2)) { append(decodedChar) }
                                    } else {
                                        withStyle(style = SpanStyle(color = SolarAccent)) { append(decodedChar) }
                                    }
                                    decodedIndex++
                                } else {
                                    if (decodedIndex == attemptCount) {
                                        withStyle(style = SpanStyle(color = SolarBg, background = SolarMuted)) { append("[$targetChar]") }
                                    } else {
                                        withStyle(style = SpanStyle(color = SolarMuted)) { append(targetChar.toString()) }
                                    }
                                }
                            }
                        }
                    }
                    Text(
                        text = annotatedString,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center,
                        letterSpacing = 1.5.sp,
                        lineHeight = 30.sp,
                    )
                } else {
                    AutoScalingText(
                        text = decodedText.ifEmpty { "START BLINKING..." },
                        maxFontSize = 48.sp,
                        textColor = SolarInk,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    )
                }
            }

            // Bottom Left: Compact Calibration Telemetry Indicator
            Text(
                text = if (thresholdInfo.isNotEmpty() && !thresholdInfo.contains("---")) {
                    thresholdInfo
                        .replace("Threshold:", "T:")
                        .replace("Short:", "•")
                        .replace("Long:", "—")
                } else {
                    "T: --- | • --- | — ---"
                },
                color = SolarMuted.copy(alpha = 0.85f),
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.BottomStart),
            )

            // Bottom Center: Last Blink Duration Indicator
            if (lastBlinkDuration != null) {
                Text(
                    text = "${lastBlinkDuration}ms",
                    color = SolarMuted,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }

            // Bottom Right: Face Tracking Indicator
            Row(
                modifier = Modifier.align(Alignment.BottomEnd),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val infiniteTransition = rememberInfiniteTransition(label = "pulse")
                val alpha by infiniteTransition.animateFloat(
                    initialValue = 1f, targetValue = 0.3f,
                    animationSpec = infiniteRepeatable(animation = tween(600), repeatMode = RepeatMode.Reverse),
                    label = "alpha",
                )
                val dotColor = if (faceDetectedState == true) SolarAccent.copy(alpha = alpha) else Color.Red.copy(alpha = alpha)
                Box(
                    modifier = Modifier.size(8.dp).clip(CircleShape).background(dotColor),
                )
                Text(
                    text = if (faceDetectedState == true) "FACE ACTIVE" else "FACE LOST",
                    color = dotColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                )
            }
        }

        // Middle Section: Buffer Capsule
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (isFlashing) SolarAccent2.copy(alpha = 0.25f) else SolarKeyBg)
                .border(
                    1.2.dp,
                    if (holdFeedbackLabel.isNotEmpty()) SolarAccent else SolarLine,
                    RoundedCornerShape(14.dp)
                )
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (displayedSymbols.isNotEmpty()) {
                LargeMorseVisualizer(
                    morseCode = displayedSymbols,
                    maxSymbols = 6,
                )
            } else {
                Text(
                    text = "<${TypingGuard.DEAD_ZONE_MS}ms IGNORED  •  HOLD >2s UNDO / CANCEL",
                    color = SolarMuted.copy(alpha = 0.7f),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    textAlign = TextAlign.Center,
                )
            }
        }

        // Bottom Section: Cheat Sheet Keypad
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.65f),
        ) {
            MorseCheatSheetGrid(
                selectedMode = keypadMode,
                onModeChange = onModeChange,
                touchInputEnabled = touchInputEnabled,
                isClearConfirmArmed = isClearConfirmArmed,
                onKeyTap = onGridKeyTap,
            )
        }
    }
}
