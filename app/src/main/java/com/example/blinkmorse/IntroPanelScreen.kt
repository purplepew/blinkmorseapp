package com.example.blinkmorse

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun IntroPanelScreen(
    shortCount: Int = 0,
    longCount: Int = 0,
    currentBuffer: String = "",
    promptMessage: String = "",
    isFlashing: Boolean = false,
    faceDetectedState: Boolean? = null,
    cameraView: (@Composable () -> Unit)? = null,
    canSkip: Boolean = false,
    sampleDurationsMs: List<Long> = emptyList(),
    statusHint: String = "",
    holdFeedbackLabel: String = "",
    isLongPhase: Boolean = false,
    onNavigateToMain: () -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolarBg)
            .windowInsetsPadding(WindowInsets.systemBars)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Top Section: Calibration & Avatar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Left: Animated Avatar Preview Demo & Live Camera Feed
            Column(
                modifier = Modifier
                    .weight(0.66f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SolarKeyBg)
                    .border(1.5.dp, SolarLine, RoundedCornerShape(16.dp))
                    .padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFEBEBEB))
                        .border(1.dp, SolarLine.copy(alpha = 0.5f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (cameraView != null) {
                        cameraView()
                    } else {
                        SimulatedAvatarSvg()
                    }
                }
                
                Spacer(modifier = Modifier.height(4.dp))
                
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(vertical = 2.dp)
                ) {
                    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
                    val alpha by infiniteTransition.animateFloat(
                        initialValue = 1f, targetValue = 0.3f,
                        animationSpec = infiniteRepeatable(animation = tween(600), repeatMode = RepeatMode.Reverse),
                        label = "alpha",
                    )
                    val dotColor = if (faceDetectedState == true) SolarAccent.copy(alpha = alpha) else Color.Red.copy(alpha = alpha)
                    
                    Box(
                        modifier = Modifier.size(8.dp).clip(CircleShape).background(dotColor)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (faceDetectedState == true) "FACE ACTIVE" else "FACE LOST",
                        color = dotColor,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }
            }

            // Right: Calibration Checklist
            Box(
                modifier = Modifier
                    .weight(0.34f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SolarKeyBg)
                    .border(1.5.dp, SolarLine, RoundedCornerShape(16.dp))
                    .padding(12.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.SpaceEvenly,
                    modifier = Modifier.fillMaxHeight(),
                ) {
                    CalibrationTask(
                        label = "$CALIBRATION_BLINK_TARGET short blinks",
                        progress = "($shortCount/$CALIBRATION_BLINK_TARGET)",
                        isChecked = shortCount >= CALIBRATION_BLINK_TARGET,
                    )
                    CalibrationTask(
                        label = "$CALIBRATION_BLINK_TARGET long blinks",
                        progress = "($longCount/$CALIBRATION_BLINK_TARGET)",
                        isChecked = longCount >= CALIBRATION_BLINK_TARGET,
                    )
                }
            }
        }

        // Main Display Board Container
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(24.dp))
                .background(SolarDisplayBg)
                .drawCyberGrid()
                .border(1.5.dp, SolarLine, RoundedCornerShape(24.dp))
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top Morse Buffer Capsule + Captured Sample Chips
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(min = 180.dp)
                            .height(36.dp)
                            .clip(CircleShape)
                            .background(if (isFlashing) SolarAccent2 else SolarKeyBg)
                            .border(1.5.dp, SolarLine, CircleShape)
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        LargeMorseVisualizer(
                            morseCode = currentBuffer,
                            maxSymbols = CALIBRATION_BLINK_TARGET
                        )
                    }

                    if (sampleDurationsMs.isNotEmpty()) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            sampleDurationsMs.takeLast(10).chunked(5).forEach { rowDurations ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    rowDurations.forEach { durationMs ->
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(SolarKeyBg)
                                                .border(
                                                    1.dp,
                                                    if (isLongPhase) SolarAccent.copy(alpha = 0.6f) else SolarAccent2.copy(alpha = 0.8f),
                                                    RoundedCornerShape(6.dp)
                                                )
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = "${durationMs}ms",
                                                color = SolarInk,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = FontFamily.Monospace
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Central Prompt & Live Hold / Status Feedback Area
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (holdFeedbackLabel.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .padding(bottom = 10.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(SolarAccent.copy(alpha = 0.18f))
                                .border(1.dp, SolarAccent, RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = holdFeedbackLabel,
                                color = SolarAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 1.sp
                            )
                        }
                    } else if (statusHint.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .padding(bottom = 10.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(SolarKeyBg)
                                .border(1.dp, SolarLine, RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = statusHint,
                                color = SolarMuted,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    Text(
                        text = promptMessage.ifEmpty { "Perform $CALIBRATION_BLINK_TARGET short blinks (dots) [$shortCount/$CALIBRATION_BLINK_TARGET]" },
                        color = SolarInk,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center,
                        letterSpacing = 1.2.sp,
                        lineHeight = 28.sp
                    )
                    
                    Spacer(modifier = Modifier.height(14.dp))
                    
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(SolarLine))
                        Spacer(modifier = Modifier.width(4.dp))
                        Box(modifier = Modifier.width(48.dp).height(1.dp).background(SolarLine))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if ((shortCount >= CALIBRATION_BLINK_TARGET) && (longCount >= CALIBRATION_BLINK_TARGET)) "CALIBRATION PASS" else "CALIBRATING...",
                            color = if ((shortCount >= CALIBRATION_BLINK_TARGET) && (longCount >= CALIBRATION_BLINK_TARGET)) SolarAccent2 else SolarMuted,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 2.sp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(modifier = Modifier.width(48.dp).height(1.dp).background(SolarLine))
                        Spacer(modifier = Modifier.width(4.dp))
                        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(SolarLine))
                    }
                }

                // Bottom Guidance Legend (Silent Dead-Zone + Gated Cue + 2s Hands-Free Undo)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(SolarKeyBg.copy(alpha = 0.7f))
                        .border(1.dp, SolarLine.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isLongPhase) {
                            "<${CalibrationGuard.DEAD_ZONE_MS}ms IGNORED  •  HOLD ≥${CalibrationGuard.LONG_BLINK_THRESHOLD_MS}ms DASH  •  HOLD >2s UNDO"
                        } else {
                            "<${CalibrationGuard.DEAD_ZONE_MS}ms IGNORED  •  ${CalibrationGuard.DEAD_ZONE_MS}–${CalibrationGuard.LONG_BLINK_THRESHOLD_MS - 1}ms DOT  •  HOLD >2s UNDO"
                        },
                        color = SolarMuted,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
