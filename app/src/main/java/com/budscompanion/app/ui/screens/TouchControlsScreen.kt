package com.budscompanion.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.budscompanion.app.data.TouchAction
import com.budscompanion.app.data.TouchEventLog
import com.budscompanion.app.data.TouchGesture
import com.budscompanion.app.data.TouchMappingConfig
import com.budscompanion.app.ui.components.OneUiCard
import com.budscompanion.app.ui.components.StatusPill
import com.budscompanion.app.ui.theme.BatteryGreen
import com.budscompanion.app.ui.theme.BoraPurple
import com.budscompanion.app.ui.theme.OneUiBlue
import com.budscompanion.app.ui.theme.OneUiBlack
import com.budscompanion.app.ui.theme.OneUiBorder
import com.budscompanion.app.ui.theme.OneUiSurfaceElevated
import com.budscompanion.app.ui.theme.TextPrimary
import com.budscompanion.app.ui.theme.TextSecondary
import com.budscompanion.app.ui.theme.TextTertiary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TouchControlsScreen(
    config: TouchMappingConfig,
    serviceRunning: Boolean,
    logs: List<TouchEventLog>,
    onBack: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onToggleService: () -> Unit,
    onUpdateAction: (TouchGesture, TouchAction) -> Unit,
    onSimulateGesture: (TouchGesture) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(OneUiBlack),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Rounded.ArrowBackIosNew, contentDescription = "Back", tint = TextPrimary)
                    }
                    Text("Touch Controls", style = MaterialTheme.typography.headlineSmall)
                }
                Switch(checked = config.enabled, onCheckedChange = onToggleEnabled)
            }
        }

        // MediaSession service status card
        item {
            OneUiCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        StatusPill(
                            label = if (serviceRunning) "Listener Active" else "Listener Stopped",
                            dotColor = if (serviceRunning) BatteryGreen else TextSecondary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "MediaSession Intercept",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Captures headset key events sent by your earbuds over Bluetooth AVRCP and maps them to your chosen actions.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    TextButton(onClick = onToggleService) {
                        Text(
                            text = if (serviceRunning) "Stop" else "Start",
                            color = OneUiBlue
                        )
                    }
                }
            }
        }

        // Gesture mapping rows
        item {
            OneUiCard {
                Text("Gesture Mapping", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(10.dp))

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TouchGesture.entries.forEach { gesture ->
                        GestureMappingRow(
                            gesture = gesture,
                            selectedAction = config.actionFor(gesture),
                            onSelectAction = { onUpdateAction(gesture, it) },
                            onSimulate = { onSimulateGesture(gesture) }
                        )
                    }
                }
            }
        }

        // Live event log with Last Key Pressed badge
        item {
            OneUiCard {
                Text("Last Key Pressed", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(6.dp))
                val last = logs.firstOrNull()
                if (last != null) {
                    val lastTime = remember(last.timestampMillis) {
                        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(last.timestampMillis))
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(OneUiSurfaceElevated)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = last.rawKeyName ?: last.gesture.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = OneUiBlue
                            )
                            Text(
                                text = buildString {
                                    last.rawKeyCode?.let { append("code $it • ") }
                                    append("${last.gesture.label} → ${last.action.label}")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Text(lastTime, style = MaterialTheme.typography.labelSmall, color = BoraPurple)
                    }
                } else {
                    Text(
                        text = "Waiting for HEADSETHOOK, PLAY_PAUSE, NEXT, or PREVIOUS...",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextTertiary
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Tap an earbud or hit ▶ above to verify how your earbuds report presses.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        if (logs.isEmpty()) {
            item {
                Text(
                    text = "No touch events captured yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTertiary,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
        } else {
            itemsIndexed(logs, key = { index, it -> "$index-${it.timestampMillis}-${it.gesture.name}" }) { _, entry ->
                val timeStr = remember(entry.timestampMillis) {
                    SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(entry.timestampMillis))
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(OneUiSurfaceElevated)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "${entry.gesture.label} → ${entry.action.label}",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = entry.source,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    Text(timeStr, style = MaterialTheme.typography.labelSmall, color = BoraPurple)
                }
            }
        }
    }
}

@Composable
private fun GestureMappingRow(
    gesture: TouchGesture,
    selectedAction: TouchAction,
    onSelectAction: (TouchAction) -> Unit,
    onSimulate: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(OneUiSurfaceElevated)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(gesture.label, style = MaterialTheme.typography.titleMedium)
            Text(gesture.hint, style = MaterialTheme.typography.bodySmall)
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Box {
                Surface(
                    onClick = { expanded = true },
                    shape = RoundedCornerShape(14.dp),
                    color = OneUiBlue.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, OneUiBlue.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = selectedAction.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = OneUiBlue
                        )
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = OneUiBlue
                        )
                    }
                }
                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    TouchAction.entries.forEach { action ->
                        DropdownMenuItem(
                            text = { Text(action.label) },
                            onClick = {
                                onSelectAction(action)
                                expanded = false
                            }
                        )
                    }
                }
            }
            IconButton(onClick = onSimulate) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Test ${gesture.label}",
                    tint = TextSecondary
                )
            }
        }
    }
}
