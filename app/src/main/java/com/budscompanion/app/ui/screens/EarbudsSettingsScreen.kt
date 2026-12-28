package com.budscompanion.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Preview
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.budscompanion.app.data.BudColorTheme
import com.budscompanion.app.data.ConnectionStatus
import com.budscompanion.app.ui.BudsUiState
import com.budscompanion.app.ui.components.BudsHeroIllustration
import com.budscompanion.app.ui.components.OneUiCard
import com.budscompanion.app.ui.components.SmartBatteryRow
import com.budscompanion.app.ui.components.StatusPill
import com.budscompanion.app.ui.theme.BatteryAmber
import com.budscompanion.app.ui.theme.BatteryGreen
import com.budscompanion.app.ui.theme.BoraPurple
import com.budscompanion.app.ui.theme.OneUiBlack
import com.budscompanion.app.ui.theme.OneUiBlue
import com.budscompanion.app.ui.theme.OneUiBorder
import com.budscompanion.app.ui.theme.OneUiSurfaceElevated
import com.budscompanion.app.ui.theme.TextPrimary
import com.budscompanion.app.ui.theme.TextSecondary
import com.budscompanion.app.ui.theme.TextTertiary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun EarbudsSettingsScreen(
    state: BudsUiState,
    onBack: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenDeviceScanner: () -> Unit,
    onOpenGattInspector: () -> Unit,
    onRefreshBattery: () -> Unit,
    onSelectColorTheme: (BudColorTheme) -> Unit,
    onToggleAutoPopup: (Boolean) -> Unit,
    onToggleSampleMode: (Boolean) -> Unit,
    onToggleAdvScan: () -> Unit,
    onClearAdvLogs: () -> Unit,
    onSetManualCaseBattery: (percent: Int?, charging: Boolean) -> Unit,
    onPreviewPopup: () -> Unit
) {
    val isConnected = state.connectionStatus == ConnectionStatus.CONNECTED
    var manualCaseSlider by remember(state.battery.casePercent) {
        mutableFloatStateOf((state.battery.casePercent ?: 50).toFloat())
    }
    var manualCaseCharging by remember(state.battery.caseCharging) {
        mutableStateOf(state.battery.caseCharging)
    }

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
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Rounded.ArrowBackIosNew, contentDescription = "Back", tint = TextPrimary)
                }
                Text("Earbuds settings", style = MaterialTheme.typography.headlineSmall)
            }
        }

        // Device visual + smart battery + colorway
        item {
            OneUiCard {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    BudsHeroIllustration(
                        colorTheme = state.budColorTheme,
                        isConnected = isConnected,
                        size = 136.dp
                    )
                    Text(state.activeDeviceName, style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = if (state.battery.hasAnyReading) "Source: ${state.battery.source.label}"
                        else "Battery not reported yet",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BudColorTheme.entries.forEach { theme ->
                            val swatch = when (theme) {
                                BudColorTheme.GRAPHITE -> Color(0xFF4B505C)
                                BudColorTheme.BORA_PURPLE -> BoraPurple
                                BudColorTheme.WHITE -> Color(0xFFE9EBF0)
                            }
                            val selected = theme == state.budColorTheme
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .border(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) OneUiBlue else OneUiBorder,
                                        shape = CircleShape
                                    )
                                    .padding(3.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .clickable { onSelectColorTheme(theme) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    SmartBatteryRow(battery = state.battery)
                    TextButton(onClick = onRefreshBattery) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = OneUiBlue)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Refresh battery & GATT", color = OneUiBlue)
                    }
                }
            }
        }

        // Debug Info Card: Passive BLE Advertisement manufacturerSpecificData logger + manual case override
        item {
            OneUiCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Debug Info • BLE Case Probe", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Charging source: ${state.battery.chargingSource}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.battery.hasChargingStateSignal) BatteryGreen else TextSecondary
                        )
                        if (state.battery.isSingleCombinedOnly && !state.battery.hasChargingStateSignal) {
                            Text(
                                text = "Live charging state not broadcast by earbud firmware",
                                style = MaterialTheme.typography.labelSmall,
                                color = BatteryAmber
                            )
                        }
                        Text(
                            text = "Passively logs manufacturerSpecificData bytes when you open the case lid or plug in USB-C.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusPill(
                        label = if (state.isAdvScanning) "Scanning" else "Idle",
                        dotColor = if (state.isAdvScanning) BatteryGreen else TextSecondary
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onToggleAdvScan) {
                        Icon(
                            imageVector = Icons.Rounded.BluetoothSearching,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = OneUiBlue
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (state.isAdvScanning) "Stop BLE Adv Scan" else "Start BLE Adv Scan",
                            color = OneUiBlue
                        )
                    }
                    if (state.advLogs.isNotEmpty()) {
                        TextButton(onClick = onClearAdvLogs) {
                            Text("Clear", color = TextSecondary)
                        }
                    }
                }

                if (state.advLogs.isEmpty()) {
                    Text(
                        text = "No manufacturer-specific BLE frames captured yet. Start scanning and open your charging case lid nearby.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.advLogs.take(8).forEach { entry ->
                            val timeStr = remember(entry.timestampMillis) {
                                SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(entry.timestampMillis))
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(OneUiSurfaceElevated)
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${entry.manufacturerIdHex} • ${entry.deviceName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = OneUiBlue,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${entry.rssi} dBm • $timeStr",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextTertiary
                                    )
                                }
                                Text(
                                    text = entry.hexBytes,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = TextPrimary
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = OneUiBorder, modifier = Modifier.padding(vertical = 12.dp))

                // Optional manual case log while inspecting raw BLE packets
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Manual case log (optional)", style = MaterialTheme.typography.labelMedium)
                    Text(
                        text = if (state.battery.isManualCaseOverride) "Active (${state.battery.casePercent}%)" else "Off",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.battery.isManualCaseOverride) BatteryAmber else TextSecondary
                    )
                }
                Slider(
                    value = manualCaseSlider,
                    onValueChange = { manualCaseSlider = it },
                    valueRange = 5f..100f,
                    colors = SliderDefaults.colors(thumbColor = BatteryAmber, activeTrackColor = BatteryAmber)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Bolt, contentDescription = null, tint = BatteryAmber, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Case charging", style = MaterialTheme.typography.bodySmall)
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = manualCaseCharging,
                            onCheckedChange = {
                                manualCaseCharging = it
                                if (state.battery.isManualCaseOverride) {
                                    onSetManualCaseBattery(manualCaseSlider.toInt(), it)
                                }
                            }
                        )
                    }
                    Row {
                        if (state.battery.isManualCaseOverride) {
                            TextButton(onClick = { onSetManualCaseBattery(null, false) }) {
                                Text("Clear", color = TextSecondary)
                            }
                        }
                        TextButton(onClick = {
                            onSetManualCaseBattery(manualCaseSlider.toInt(), manualCaseCharging)
                        }) {
                            Text("Apply", color = OneUiBlue)
                        }
                    }
                }
            }
        }

        // Sound & Diagnostics grouped card
        item {
            OneUiCard {
                SettingsRow(
                    icon = Icons.Rounded.Equalizer,
                    iconTint = OneUiBlue,
                    title = "Equalizer",
                    subtitle = if (state.equalizer.isEnabled) "${state.equalizer.preset.label} • 5-band + Bass Boost" else "Off",
                    onClick = onOpenEqualizer
                )
                HorizontalDivider(color = OneUiBorder, modifier = Modifier.padding(vertical = 10.dp))
                SettingsRow(
                    icon = Icons.Rounded.Bluetooth,
                    iconTint = Color(0xFF4CD964),
                    title = "Bluetooth connections",
                    subtitle = state.activeDeviceAddress ?: "Scan, pair & switch earbuds",
                    onClick = onOpenDeviceScanner
                )
                HorizontalDivider(color = OneUiBorder, modifier = Modifier.padding(vertical = 10.dp))
                SettingsRow(
                    icon = Icons.Rounded.GraphicEq,
                    iconTint = BatteryAmber,
                    title = "GATT service inspector",
                    subtitle = if (state.gattServices.isEmpty()) "Probe exposed Bluetooth UUIDs" else "${state.gattServices.size} services discovered",
                    onClick = onOpenGattInspector
                )
            }
        }

        // Connection pop-up toggles
        item {
            OneUiCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Notifications, contentDescription = null, tint = OneUiBlue)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("Auto connection pop-up", style = MaterialTheme.typography.titleMedium)
                            Text("Show card & live notification when buds connect", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Switch(checked = state.autoPopupEnabled, onCheckedChange = onToggleAutoPopup)
                }

                HorizontalDivider(color = OneUiBorder, modifier = Modifier.padding(vertical = 10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Preview, contentDescription = null, tint = BoraPurple)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("Diagnostics mode", style = MaterialTheme.typography.titleMedium)
                            Text("Keep live BLE probe shortcuts visible", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Switch(checked = state.samplePreviewMode, onCheckedChange = onToggleSampleMode)
                }

                Spacer(modifier = Modifier.height(4.dp))
                TextButton(
                    onClick = onPreviewPopup,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Preview Pop-up Card", color = OneUiBlue)
                }
            }
        }
    }
}

@Composable
private fun SettingsRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = TextSecondary)
    }
}
