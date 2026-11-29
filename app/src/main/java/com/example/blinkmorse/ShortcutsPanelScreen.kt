package com.example.blinkmorse

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ShortcutsPanelScreen(
    currentSymbols: String = "",
    textAssistLanguage: TextAssistLanguage = TextAssistLanguage.BOTH,
    onClose: () -> Unit,
) {
    var selectedLanguage by remember(textAssistLanguage) {
        mutableStateOf(
            when (textAssistLanguage) {
                TextAssistLanguage.EN -> ShortcutLanguage.EN
                TextAssistLanguage.FIL -> ShortcutLanguage.FIL
                TextAssistLanguage.BOTH, TextAssistLanguage.OFF -> null
            },
        )
    }
    val filters = listOf(null to "ALL", ShortcutLanguage.EN to "EN", ShortcutLanguage.FIL to "FIL")

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(SolarBg.copy(alpha = 0.85f))
            .windowInsetsPadding(WindowInsets.systemBars)
            .padding(16.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxHeight)
                .clip(RoundedCornerShape(24.dp))
                .background(SolarBg)
                .drawCyberGrid()
                .border(1.5.dp, SolarLine, RoundedCornerShape(24.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .widthIn(min = 160.dp)
                    .height(36.dp)
                    .clip(CircleShape)
                    .background(SolarKeyBg)
                    .border(1.5.dp, SolarLine, CircleShape)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                LargeMorseVisualizer(morseCode = currentSymbols, maxSymbols = 6)
            }

            Text(
                text = "WORD SHORTCUTS GUIDE",
                color = SolarInk,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp,
                modifier = Modifier.padding(vertical = 14.dp),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
            ) {
                filters.forEach { (language, label) ->
                    val selected = selectedLanguage == language
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (selected) SolarAccent else SolarKeyBg)
                            .border(1.dp, if (selected) SolarAccent else SolarLine, RoundedCornerShape(16.dp))
                            .clickable { selectedLanguage = language }
                            .padding(horizontal = 16.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = label,
                            color = if (selected) SolarBg else SolarInk,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            if (textAssistLanguage == TextAssistLanguage.OFF) {
                Text(
                    text = "Text Assist is OFF. Change it in Menu.",
                    color = SolarMuted,
                    fontSize = 9.sp,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                ShortcutCategory.values().forEach { category ->
                    val categoryEntries = ShortcutDictionary.entries.filter {
                        it.category == category && (selectedLanguage == null || it.language == selectedLanguage)
                    }
                    if (categoryEntries.isNotEmpty()) {
                        item(key = "category-${category.name}") {
                            Text(
                                text = category.displayTitle,
                                color = SolarAccent2,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(SolarKeyBg)
                                    .border(1.dp, SolarLine, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                            )
                        }
                        items(
                            items = categoryEntries,
                            key = { "${it.language}-${it.shortcut}" },
                        ) { entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = entry.shortcut,
                                    color = SolarInk,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier.width(64.dp),
                                )
                                Text(
                                    text = "→  ${entry.expansion}",
                                    color = SolarInk,
                                    fontSize = 11.sp,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = entry.language.name,
                                    color = SolarMuted,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = "Type shortcut + Space (..--) or Speak (.-.-) to expand. Blink Backspace (...-.) to undo.",
                color = SolarMuted,
                fontSize = 9.sp,
                modifier = Modifier.padding(top = 12.dp, bottom = 10.dp),
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(SolarKeyBg)
                        .border(1.dp, SolarAccent, RoundedCornerShape(12.dp))
                        .clickable { onClose() }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("CLOSE", color = SolarAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        MorseVisualizer(morseCode = "..-.-", dotColor = SolarAccent2, dashColor = SolarAccent)
                    }
                }
            }
        }
    }
}
