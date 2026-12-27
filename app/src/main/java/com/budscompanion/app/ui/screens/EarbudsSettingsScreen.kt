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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.budscompanion.app.data.BudColorTheme
import com.budscompanion.app.data.ConnectionStatus
import com.budscompanion.app.ui.BudsUiState
import com.budscompanion.app.ui.components.BatteryBadge
import com.budscompanion.app.ui.components.BudsHeroIllustration
import com.budscompanion.app.ui.components.OneUiCard
import com.budscompanion.app.ui.theme.BatteryAmber
import com.budscompanion.app.ui.theme.BoraPurple
import com.budscompanion.app.ui.theme.OneUiBlack
import com.budscompanion.app.ui.theme.OneUiBlue
import com.budscompanion.app.ui.theme.OneUiBorder
import com.budscompanion.app.ui.theme.TextPrimary
import com.budscompanion.app.ui.theme.TextSecondary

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
    onPreviewPopup: () -> Unit
) {
    val isConnected = state.connectionStatus == ConnectionStatus.CONNECTED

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

        // Device visual + battery + colorway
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BatteryBadge("LEFT", state.battery.effectiveLeft, Modifier.weight(1f))
                        BatteryBadge("RIGHT", state.battery.effectiveRight, Modifier.weight(1f))
                        BatteryBadge("CASE", state.battery.casePercent, Modifier.weight(1f))
                    }
                    TextButton(onClick = onRefreshBattery) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = OneUiBlue)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Refresh battery & GATT", color = OneUiBlue)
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

        // Connection pop-up & Demo preview toggles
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
                            Text("Show card with battery when buds connect", style = MaterialTheme.typography.bodySmall)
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
                            Text("Sample preview mode", style = MaterialTheme.typography.titleMedium)
                            Text("Show mock battery levels before pairing", style = MaterialTheme.typography.bodySmall)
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
