package com.budscompanion.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.budscompanion.app.data.GattCharacteristicInfo
import com.budscompanion.app.data.GattLogEntry
import com.budscompanion.app.data.GattServiceInfo
import com.budscompanion.app.ui.theme.BatteryAmber
import com.budscompanion.app.ui.theme.BatteryGreen
import com.budscompanion.app.ui.theme.BatteryRed
import com.budscompanion.app.ui.theme.BoraPurple
import com.budscompanion.app.ui.theme.OneUiBlack
import com.budscompanion.app.ui.theme.OneUiBlue
import com.budscompanion.app.ui.theme.OneUiBorder
import com.budscompanion.app.ui.theme.OneUiSurface
import com.budscompanion.app.ui.theme.OneUiSurfaceElevated
import com.budscompanion.app.ui.theme.TextPrimary
import com.budscompanion.app.ui.theme.TextSecondary
import com.budscompanion.app.ui.theme.TextTertiary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GattInspectorSheet(
    gattConnected: Boolean,
    services: List<GattServiceInfo>,
    classicSdpUuids: List<String>,
    logs: List<GattLogEntry>,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    onReadCharacteristic: (serviceUuid: String, charUuid: String) -> Unit,
    onToggleNotify: (serviceUuid: String, charUuid: String, enable: Boolean) -> Unit,
    onWriteHex: (serviceUuid: String, charUuid: String, hex: String, withoutResponse: Boolean) -> Unit,
    onClearLogs: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedChar by remember { mutableStateOf<GattCharacteristicInfo?>(null) }
    var hexInput by remember { mutableStateOf("01 00") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = OneUiSurface,
        contentColor = TextPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .height(620.dp)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("GATT Service Inspector", style = MaterialTheme.typography.headlineSmall)
                        Spacer(modifier = Modifier.height(4.dp))
                        StatusPill(
                            label = if (gattConnected) "BLE GATT Connected" else "Classic BT Only / Waiting",
                            dotColor = if (gattConnected) BatteryGreen else BatteryAmber
                        )
                    }
                    TextButton(onClick = onRefresh) {
                        Text("Re-probe", color = OneUiBlue)
                    }
                }
            }

            // Test Write Hex Sender (shown when user picks a characteristic)
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = OneUiSurfaceElevated,
                    border = BorderStroke(1.dp, OneUiBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Test Write (Hex Sender)", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(2.dp))
                        val target = selectedChar
                        Text(
                            text = if (target != null) {
                                "Target: ${target.shortUuid} (${target.propertiesLabel})"
                            } else {
                                "Tap any characteristic below to select it for Test Write."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (target != null) OneUiBlue else TextSecondary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = hexInput,
                            onValueChange = { hexInput = it },
                            label = { Text("Hex bytes (e.g. 01 02 FF)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                color = TextPrimary
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    target?.let {
                                        onWriteHex(it.serviceUuid, it.uuid, hexInput, false)
                                    }
                                },
                                enabled = target != null && gattConnected,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = OneUiBlue,
                                    contentColor = OneUiBlack
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Write", fontWeight = FontWeight.SemiBold)
                            }
                            OutlinedButton(
                                onClick = {
                                    target?.let {
                                        onWriteHex(it.serviceUuid, it.uuid, hexInput, true)
                                    }
                                },
                                enabled = target != null && gattConnected,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Write NR")
                            }
                        }
                    }
                }
            }

            // Discovered GATT Services
            if (services.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = OneUiSurfaceElevated,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No BLE GATT services discovered yet. Some replica earbuds only use Classic Bluetooth (code 147 timeout). Check the Classic SDP UUIDs below or tap Re-probe.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            } else {
                items(services, key = { it.serviceUuid }) { service ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(OneUiSurfaceElevated)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column {
                            Text(service.label, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = service.serviceUuid,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = TextTertiary
                            )
                        }
                        service.characteristics.forEach { ch ->
                            val isSelected = selectedChar?.serviceUuid == ch.serviceUuid &&
                                selectedChar?.uuid == ch.uuid
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (isSelected) OneUiBlue.copy(alpha = 0.14f)
                                        else OneUiSurface
                                    )
                                    .clickable { selectedChar = ch }
                                    .padding(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = ch.shortUuid,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontFamily = FontFamily.Monospace,
                                            color = OneUiBlue
                                        )
                                        Text(
                                            text = ch.propertiesLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
                                        )
                                    }
                                    ch.cachedValuePreview?.let { preview ->
                                        Text(
                                            text = preview,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = FontFamily.Monospace,
                                            color = TextPrimary
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (ch.isReadable) {
                                        ActionChip(
                                            label = "Read",
                                            color = OneUiBlue,
                                            onClick = { onReadCharacteristic(service.serviceUuid, ch.uuid) }
                                        )
                                    }
                                    if (ch.isNotifiable) {
                                        ActionChip(
                                            label = if (ch.notificationsEnabled) "Notify ON" else "Notify",
                                            color = if (ch.notificationsEnabled) BatteryGreen else BoraPurple,
                                            onClick = {
                                                onToggleNotify(
                                                    service.serviceUuid,
                                                    ch.uuid,
                                                    !ch.notificationsEnabled
                                                )
                                            }
                                        )
                                    }
                                    if (ch.isWritable || ch.isWriteNoResponse) {
                                        ActionChip(
                                            label = if (isSelected) "Selected" else "Select Write",
                                            color = BatteryAmber,
                                            onClick = { selectedChar = ch }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Classic BT SDP UUIDs (super useful when BLE times out)
            if (classicSdpUuids.isNotEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(OneUiSurfaceElevated)
                            .padding(14.dp)
                    ) {
                        Text("Classic BT SDP UUIDs", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(4.dp))
                        classicSdpUuids.forEach { uuid ->
                            Text(
                                text = formatClassicUuidLabel(uuid),
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = if (uuid.contains("2e73a4ad")) BatteryGreen else TextSecondary,
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            // Live Notification & TX/RX Logger
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Notification & TX/RX Log", style = MaterialTheme.typography.titleMedium)
                    if (logs.isNotEmpty()) {
                        TextButton(onClick = onClearLogs) {
                            Text("Clear", color = OneUiBlue)
                        }
                    }
                }
            }

            if (logs.isEmpty()) {
                item {
                    Text(
                        text = "No GATT packets logged yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextTertiary,
                        modifier = Modifier.padding(bottom = 24.dp)
                    )
                }
            } else {
                itemsIndexed(logs, key = { idx, item -> "$idx-${item.timestampMillis}-${item.uuidShort}" }) { _, entry ->
                    val timeStr = remember(entry.timestampMillis) {
                        SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault()).format(Date(entry.timestampMillis))
                    }
                    val badgeColor = when (entry.direction) {
                        "TX" -> BatteryAmber
                        "RX" -> OneUiBlue
                        "NOTIFY" -> BatteryGreen
                        "ERR" -> BatteryRed
                        else -> TextSecondary
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(OneUiSurfaceElevated)
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = entry.direction,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = badgeColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(52.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${entry.uuidShort} ${entry.hexPayload}".trim(),
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = TextPrimary
                            )
                            if (entry.note.isNotBlank()) {
                                Text(
                                    text = entry.note,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                        Text(
                            text = timeStr.substring(0, 8),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = TextTertiary
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun ActionChip(
    label: String,
    color: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

private fun formatClassicUuidLabel(uuid: String): String = when {
    uuid.startsWith("00001101-") -> "SPP (0x1101) • $uuid"
    uuid.startsWith("0000110b-") -> "A2DP Sink (0x110B)"
    uuid.startsWith("0000110e-") -> "AVRCP Remote (0x110E)"
    uuid.startsWith("0000110c-") -> "AVRCP Target (0x110C)"
    uuid.startsWith("0000111e-") -> "HFP Hands-Free (0x111E)"
    uuid.contains("2e73a4ad") -> "Samsung Buds SPP! • $uuid"
    else -> uuid
}
