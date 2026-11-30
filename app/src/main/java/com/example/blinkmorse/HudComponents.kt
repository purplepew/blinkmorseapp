package com.example.blinkmorse

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// --- Theme & Colors (Solar Arcade) ---
val SolarBg = Color(0xFFF5E8CB)
val SolarInk = Color(0xFF3A2419)
val SolarMuted = Color(0xFF8E6B4C)
val SolarLine = Color(0xFFD5BB94)
val SolarKeyBg = Color(0x73FFFFFF) // ~45% white for translucent surfaces
val SolarDisplayBg = Color(0xFFF1D7A5)
val SolarAccent = Color(0xFFE85C37) // Orange-red (Active/Dash)
val SolarAccent2 = Color(0xFFEFA832) // Golden-yellow (Dot)

private val ALPHABET_MORSE_MAP = listOf(
    "A" to ".-", "B" to "-...", "C" to "-.-.", "D" to "-..", "E" to ".", "F" to "..-.",
    "G" to "--.", "H" to "....", "I" to "..", "J" to ".---", "K" to "-.-", "L" to ".-..",
    "M" to "--", "N" to "-.", "O" to "---", "P" to ".--.", "Q" to "--.-", "R" to ".-.",
    "S" to "...", "T" to "-", "U" to "..-", "V" to "...-", "W" to ".--", "X" to "-..-",
    "Y" to "-.--", "Z" to "--..",
)
private val NUMBER_MORSE_MAP = listOf(
    "1" to ".----", "2" to "..---", "3" to "...--", "4" to "....-", "5" to ".....",
    "6" to "-....", "7" to "--...", "8" to "---..", "9" to "----.", "0" to "-----",
)
private val ALPHABET_MORSE_ROWS = ALPHABET_MORSE_MAP.chunked(5)
private val NUMBER_MORSE_ROWS = NUMBER_MORSE_MAP.chunked(5)

@Composable
fun FaceTrackingStatusBadge(
    faceDetectedState: Boolean?,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 10.sp,
    spacing: Dp = 6.dp,
) {
    val infiniteTransition = androidx.compose.animation.core.rememberInfiniteTransition(label = "pulse")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.3f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = androidx.compose.animation.core.tween(600),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse,
        ),
        label = "alpha",
    )
    val detected = faceDetectedState == true
    val color = if (detected) SolarAccent else Color.Red

    Row(
        modifier = modifier.graphicsLayer { this.alpha = alpha },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = if (detected) "FACE ACTIVE" else "FACE LOST",
            color = color,
            fontSize = fontSize,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
        )
    }
}

@Composable
fun CalibrationTask(label: String, progress: String, isChecked: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Checkbox(
            checked = isChecked,
            onCheckedChange = null,
            colors = CheckboxDefaults.colors(
                checkedColor = SolarAccent,
                checkmarkColor = SolarBg,
                uncheckedColor = SolarMuted,
            ),
            modifier = Modifier
                .size(18.dp)
                .border(1.dp, if (isChecked) SolarAccent else SolarMuted, RoundedCornerShape(4.dp)),
        )
        Text(
            text = buildAnnotatedString {
                withStyle(style = SpanStyle(color = SolarInk, fontWeight = FontWeight.Bold)) {
                    append("$label ")
                }
                withStyle(
                    style = SpanStyle(
                        color = if (isChecked) SolarAccent else SolarMuted,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                    )
                ) {
                    append(progress)
                }
            },
            fontSize = 12.sp,
            lineHeight = 16.sp,
        )
    }
}

@Composable
fun SimulatedAvatarSvg() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        
        drawCircle(
            color = Color(0xFFFDD8B5),
            radius = w * 0.26f,
            center = Offset(w * 0.5f, h * 0.5f)
        )
        
        val bangsPath = Path().apply {
            moveTo(w * 0.28f, h * 0.38f)
            quadraticTo(w * 0.5f, h * 0.22f, w * 0.72f, h * 0.38f)
            quadraticTo(w * 0.62f, h * 0.32f, w * 0.5f, h * 0.32f)
            quadraticTo(w * 0.38f, h * 0.32f, w * 0.28f, h * 0.38f)
        }
        drawPath(bangsPath, color = Color(0xFF1E1822))

        val eyePath1 = Path().apply {
            moveTo(w * 0.38f, h * 0.48f)
            quadraticTo(w * 0.42f, h * 0.44f, w * 0.46f, h * 0.48f)
        }
        val eyePath2 = Path().apply {
            moveTo(w * 0.54f, h * 0.48f)
            quadraticTo(w * 0.58f, h * 0.44f, w * 0.62f, h * 0.48f)
        }
        drawPath(eyePath1, color = Color(0xFF333333), style = Stroke(width = 4f))
        drawPath(eyePath2, color = Color(0xFF333333), style = Stroke(width = 4f))

        val smilePath = Path().apply {
            moveTo(w * 0.44f, h * 0.61f)
            quadraticTo(w * 0.5f, h * 0.66f, w * 0.56f, h * 0.61f)
        }
        drawPath(smilePath, color = Color(0xFFE06666), style = Stroke(width = 3f))

        val suitPath = Path().apply {
            moveTo(w * 0.28f, h * 0.78f)
            lineTo(w * 0.5f, h * 0.88f)
            lineTo(w * 0.72f, h * 0.78f)
            lineTo(w * 0.78f, h * 1.0f)
            lineTo(w * 0.22f, h * 1.0f)
            close()
        }
        drawPath(suitPath, color = Color(0xFF2D3748))
    }
}

fun Modifier.drawCyberGrid(gridColor: Color = SolarLine.copy(alpha = 0.5f)) = this.drawBehind {
    val gridSize = 32.dp.toPx() // Slightly wider grid spacing for blueprint feel
    
    var x = 0f
    while (x < size.width) {
        drawLine(color = gridColor, start = Offset(x, 0f), end = Offset(x, size.height), strokeWidth = 1f)
        x += gridSize
    }
    
    var y = 0f
    while (y < size.height) {
        drawLine(color = gridColor, start = Offset(0f, y), end = Offset(size.width, y), strokeWidth = 1f)
        y += gridSize
    }
}

@Composable
fun MorseVisualizer(
    morseCode: String, 
    dotColor: Color = SolarAccent2,
    dashColor: Color = SolarAccent,
) {
    val scaleRatio = if (morseCode.length >= 5) 0.65f else 1f
    val dotSize = (6.dp * scaleRatio)
    val dashWidth = (14.dp * scaleRatio)
    val dashHeight = (6.dp * scaleRatio)
    val gap = (2.5.dp * scaleRatio)

    Row(
        horizontalArrangement = Arrangement.spacedBy(gap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        morseCode.forEach { char ->
            if (char == '.') {
                Box(
                    modifier = Modifier
                        .size(dotSize) 
                        .clip(CircleShape)
                        .background(dotColor),
                )
            } else if (char == '-') {
                Box(
                    modifier = Modifier
                        .width(dashWidth) 
                        .height(dashHeight)
                        .clip(RoundedCornerShape(dashHeight / 2))
                        .background(dashColor),
                )
            }
        }
    }
}

@Composable
fun LargeMorseVisualizer(
    morseCode: String,
    modifier: Modifier = Modifier,
    dotColor: Color = SolarAccent2,
    dashColor: Color = SolarAccent,
    maxSymbols: Int = 10
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        morseCode.take(maxSymbols).forEach { char ->
            if (char == '.') {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            } else if (char == '-') {
                Box(
                    modifier = Modifier
                        .width(28.dp)
                        .height(12.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(dashColor)
                )
            }
        }
    }
}

enum class KeypadMode { ABC, NUMBERS }

@Composable
fun MorseCheatSheetGrid(
    selectedMode: KeypadMode = KeypadMode.ABC,
    onModeChange: (KeypadMode) -> Unit = {},
    touchInputEnabled: Boolean = false,
    isClearConfirmArmed: Boolean = false,
    onKeyTap: (token: String, morseCode: String) -> Unit = { _, _ -> },
) {
    val currentRows = if (selectedMode == KeypadMode.ABC) {
        ALPHABET_MORSE_ROWS
    } else {
        NUMBER_MORSE_ROWS
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Keypad Mode Switcher Bar (ABC / 123) + Hands-Free Morse Visualizer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 2.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(SolarKeyBg)
                    .border(1.dp, SolarLine, RoundedCornerShape(12.dp))
                    .padding(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selectedMode == KeypadMode.ABC) SolarAccent else Color.Transparent)
                        .clickable { onModeChange(KeypadMode.ABC) }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "ABC",
                        color = if (selectedMode == KeypadMode.ABC) SolarBg else SolarMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selectedMode == KeypadMode.NUMBERS) SolarAccent else Color.Transparent)
                        .clickable { onModeChange(KeypadMode.NUMBERS) }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "123",
                        color = if (selectedMode == KeypadMode.NUMBERS) SolarBg else SolarMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                MorseVisualizer(morseCode = ".-.-.", dotColor = SolarAccent2, dashColor = SolarAccent)
                Spacer(modifier = Modifier.width(4.dp))
            }
        }

        currentRows.forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                rowItems.forEach { (symbol, morse) ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(SolarKeyBg)
                            .border(1.5.dp, SolarLine, RoundedCornerShape(8.dp))
                            .then(
                                if (touchInputEnabled) {
                                    Modifier.clickable { onKeyTap(symbol, morse) }
                                } else {
                                    Modifier
                                }
                            )
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = symbol,
                                color = SolarInk, 
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            MorseVisualizer(morseCode = morse)
                        }
                    }
                }
                
                if (rowItems.size < chunkSize) {
                    repeat(chunkSize - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
        
        Spacer(modifier = Modifier.height(6.dp))
        
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SpecialSignal("SPEAK", ".-.-", modifier = Modifier.weight(1f), enabled = touchInputEnabled) {
                onKeyTap("<SPEAK>", ".-.-")
            }
            SpecialSignal("SPACE", "..--", modifier = Modifier.weight(1f), enabled = touchInputEnabled) {
                onKeyTap(" ", "..--")
            }
            SpecialSignal("BS", "...-.", modifier = Modifier.weight(1f), enabled = touchInputEnabled) {
                onKeyTap("<BS>", "...-.")
            }
            SpecialSignal(
                "CLEAR",
                "...---",
                modifier = Modifier.weight(1f),
                enabled = touchInputEnabled,
                isHighlighted = isClearConfirmArmed,
            ) {
                onKeyTap("<CLEAR>", "...---")
            }
        }
    }
}

@Composable
fun SpecialSignal(
    label: String,
    morse: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = false,
    isHighlighted: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(SolarKeyBg)
            .border(1.5.dp, if (isHighlighted) SolarAccent else SolarLine, RoundedCornerShape(8.dp))
            .then(if (enabled && onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = label, 
                color = if (isHighlighted) SolarAccent else SolarInk,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
            )
            Spacer(modifier = Modifier.height(2.dp))
            MorseVisualizer(morseCode = morse) 
        }
    }
}

@Suppress("unused")
@Composable
fun AutoScalingText(
    text: String,
    modifier: Modifier = Modifier,
    maxFontSize: TextUnit = 32.sp,
    minFontSize: TextUnit = 14.sp,
    textColor: Color = SolarInk,
) {
    var currentFontSize by remember(text) { mutableStateOf(maxFontSize) }
    var readyToDraw by remember(text) { mutableStateOf(false) }

    Text(
        text = text,
        color = textColor,
        fontSize = currentFontSize,
        fontWeight = FontWeight.ExtraBold,
        textAlign = TextAlign.Center,
        letterSpacing = 1.5.sp,
        lineHeight = (currentFontSize.value * 1.25f).sp,
        softWrap = true,
        overflow = TextOverflow.Clip,
        modifier = modifier
            .fillMaxWidth()
            .drawWithContent {
                if (readyToDraw) {
                    drawContent()
                }
            },
        onTextLayout = { textLayoutResult ->
            if (textLayoutResult.hasVisualOverflow && (currentFontSize > minFontSize)) {
                currentFontSize = (currentFontSize.value * 0.9f).sp
            } else {
                readyToDraw = true
            }
        }
    )
}
