package com.example.blinkmorse

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.*

enum class HistoryFilter { ALL, URGENT, DRAFTS }

@Composable
fun HistoryPanelScreen(
    currentSymbols: String = "",
    historyEntries: List<HistoryEntry>,
    onClose: () -> Unit,
    onSpeakClick: (HistoryEntry) -> Unit,
    onDeleteEntry: (HistoryEntry) -> Unit,
    onClearAll: () -> Unit
) {
    var selectedFilter by remember { mutableStateOf(HistoryFilter.ALL) }
    var clearConfirmState by remember { mutableStateOf(ClearConfirmState(null)) }
    
    val context = LocalContext.current
    val nowMs = System.currentTimeMillis()
    
    // Auto-timeout clear confirm state
    LaunchedEffect(clearConfirmState) {
        if (clearConfirmState.isArmed(System.currentTimeMillis())) {
            kotlinx.coroutines.delay(TouchInputGuard.CLEAR_CONFIRM_WINDOW_MS)
            clearConfirmState = ClearConfirmState(null)
        }
    }

    val groupedEntries = remember(historyEntries, selectedFilter) {
        val filtered = when (selectedFilter) {
            HistoryFilter.ALL -> historyEntries
            HistoryFilter.URGENT -> historyEntries.filter { it.kind == HistoryEntryKind.URGENT }
            HistoryFilter.DRAFTS -> historyEntries.filter { it.kind == HistoryEntryKind.DRAFT }
        }
        
        val formatGroup = SimpleDateFormat("MMM d", Locale.US)
        val todayStr = formatGroup.format(Date(nowMs))
        val yesterdayStr = formatGroup.format(Date(nowMs - 24L * 60 * 60 * 1000))
        
        filtered.groupBy { 
            val d = formatGroup.format(Date(it.timestampMs))
            when (d) {
                todayStr -> "TODAY"
                yesterdayStr -> "YESTERDAY"
                else -> d
            }
        }
    }

    val timeFormat = remember { SimpleDateFormat("h:mm a", Locale.US) }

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
                text = "COMMUNICATION HISTORY",
                color = SolarInk,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(vertical = 12.dp),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HistoryFilter.entries.forEach { filter ->
                        val selected = selectedFilter == filter
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) SolarAccent else SolarKeyBg)
                                .border(1.dp, if (selected) SolarAccent else SolarLine, RoundedCornerShape(12.dp))
                                .clickable { selectedFilter = filter }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = filter.name,
                                color = if (selected) SolarBg else SolarInk,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
                
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(SolarKeyBg)
                        .border(1.dp, SolarLine, RoundedCornerShape(12.dp))
                        .clickable {
                            val shareText = CommunicationHistoryStore.formatShareSummary(historyEntries, System.currentTimeMillis())
                            val sendIntent = Intent().apply {
                                action = Intent.ACTION_SEND
                                putExtra(Intent.EXTRA_TEXT, shareText)
                                type = "text/plain"
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share History"))
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text("SHARE", color = SolarInk, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
            
            if (groupedEntries.isEmpty()) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        text = "No history found for this filter.",
                        color = SolarMuted,
                        fontSize = 11.sp,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    groupedEntries.forEach { (dayString, entries) ->
                        item(key = "day-$dayString") {
                            Text(
                                text = dayString,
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
                            items = entries,
                            key = { it.id }
                        ) { entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(SolarDisplayBg.copy(alpha = 0.5f))
                                    .border(1.dp, SolarLine.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = timeFormat.format(Date(entry.timestampMs)),
                                            color = SolarMuted,
                                            fontSize = 9.sp,
                                        )
                                        
                                        val badgeColor = when(entry.kind) {
                                            HistoryEntryKind.URGENT -> SolarAccent
                                            HistoryEntryKind.DRAFT -> SolarAccent2
                                            else -> SolarMuted
                                        }
                                        Text(
                                            text = entry.kind.name,
                                            color = badgeColor,
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        
                                        if (entry.repeatCount > 1) {
                                            Text(
                                                text = "x${entry.repeatCount}",
                                                color = SolarAccent,
                                                fontSize = 8.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                    
                                    Text(
                                        text = entry.text,
                                        color = SolarInk,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                                
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(SolarKeyBg)
                                            .border(1.dp, SolarLine, RoundedCornerShape(8.dp))
                                            .clickable { onSpeakClick(entry) }
                                            .padding(8.dp)
                                    ) {
                                        Text("REPLAY", color = SolarInk, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                    }
                                    
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(SolarKeyBg)
                                            .border(1.dp, SolarMuted, RoundedCornerShape(8.dp))
                                            .clickable { onDeleteEntry(entry) }
                                            .padding(8.dp)
                                    ) {
                                        Text("DEL", color = SolarMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val isArmed = clearConfirmState.isArmed(System.currentTimeMillis())
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isArmed) SolarAccent.copy(alpha=0.3f) else SolarKeyBg)
                        .border(1.dp, if (isArmed) SolarAccent else SolarMuted, RoundedCornerShape(12.dp))
                        .clickable {
                            val (newState, outcome) = TouchInputGuard.handleClearTap("", clearConfirmState, System.currentTimeMillis())
                            clearConfirmState = newState
                            if (outcome == ClearTapOutcome.CONFIRMED_CLEAR || (historyEntries.isEmpty() && outcome == ClearTapOutcome.BOARD_EMPTY)) {
                                onClearAll()
                                clearConfirmState = ClearConfirmState(null)
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = if (isArmed) "CONFIRM?" else "CLEAR ALL",
                        color = if (isArmed) SolarAccent else SolarMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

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