package com.budscompanion.app.ui.components

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.budscompanion.app.data.DiscoveredDevice
import com.budscompanion.app.ui.theme.BatteryGreen
import com.budscompanion.app.ui.theme.OneUiBlue
import com.budscompanion.app.ui.theme.OneUiSurface
import com.budscompanion.app.ui.theme.OneUiSurfaceElevated
import com.budscompanion.app.ui.theme.TextPrimary
import com.budscompanion.app.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceScanSheet(
    isScanning: Boolean,
    pairedDevices: List<DiscoveredDevice>,
    scannedDevices: List<DiscoveredDevice>,
    activeAddress: String?,
    samplePreviewMode: Boolean,
    autoPopupEnabled: Boolean,
    onDismiss: () -> Unit,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onDeviceSelected: (DiscoveredDevice) -> Unit,
    onToggleSampleMode: (Boolean) -> Unit,
    onToggleAutoPopup: (Boolean) -> Unit,
    onPreviewPopup: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = OneUiSurface,
        contentColor = TextPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Connect Earbuds", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = if (isScanning) "Scanning Classic BT & BLE..." else "Tap a device to pair or connect",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isScanning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = OneUiBlue
                        )
                        TextButton(onClick = onStopScan) { Text("Stop") }
                    } else {
                        IconButton(onClick = onStartScan) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Scan", tint = OneUiBlue)
                        }
                    }
                    IconButton(onClick = {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                        }
                    }) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Bluetooth Settings", tint = TextSecondary)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Quick toggles
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(OneUiSurfaceElevated)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Auto connection pop-up", style = MaterialTheme.typography.titleMedium)
                    Text("Show battery card when earbuds connect", style = MaterialTheme.typography.bodySmall)
                }
                Switch(checked = autoPopupEnabled, onCheckedChange = onToggleAutoPopup)
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(OneUiSurfaceElevated)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Sample preview mode", style = MaterialTheme.typography.titleMedium)
                    Text("Preview UI with mock battery levels", style = MaterialTheme.typography.bodySmall)
                }
                Switch(checked = samplePreviewMode, onCheckedChange = onToggleSampleMode)
            }

            TextButton(onClick = onPreviewPopup, modifier = Modifier.align(Alignment.End)) {
                Text("Preview Pop-up Card", color = OneUiBlue)
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    SectionHeader(
                        title = "Paired Devices",
                        subtitle = if (pairedDevices.isEmpty()) "No bonded Bluetooth devices found" else null
                    )
                }
                items(pairedDevices, key = { "p-${it.address}" }) { device ->
                    DeviceRow(
                        device = device,
                        isActive = device.address == activeAddress,
                        onClick = { onDeviceSelected(device) }
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    SectionHeader(
                        title = "Nearby Devices",
                        subtitle = if (scannedDevices.isEmpty()) {
                            if (isScanning) "Searching for nearby earbuds..." else "Tap refresh to scan"
                        } else null
                    )
                }
                items(scannedDevices, key = { "s-${it.address}" }) { device ->
                    DeviceRow(
                        device = device,
                        isActive = device.address == activeAddress,
                        onClick = { onDeviceSelected(device) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DeviceRow(
    device: DiscoveredDevice,
    isActive: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(OneUiSurfaceElevated)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background((if (isActive) BatteryGreen else OneUiBlue).copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (device.isAudioDevice) Icons.Rounded.Headphones else Icons.Rounded.Bluetooth,
                contentDescription = null,
                tint = if (isActive) BatteryGreen else OneUiBlue,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(device.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            val tags = buildList {
                if (device.isBonded) add("Paired")
                if (device.isBle) add("BLE")
                device.rssi?.let { add("${it} dBm") }
                add(device.address)
            }.joinToString(" • ")
            Text(tags, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        Text(
            text = when {
                isActive -> "Active"
                device.isBonded -> "Connect"
                else -> "Pair"
            },
            style = MaterialTheme.typography.labelMedium,
            color = if (isActive) BatteryGreen else OneUiBlue
        )
    }
}
