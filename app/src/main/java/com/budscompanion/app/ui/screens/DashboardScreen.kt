package com.budscompanion.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.NoiseControlOff
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SpatialTracking
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.budscompanion.app.data.NoiseControlMode
import com.budscompanion.app.ui.BudsUiState
import com.budscompanion.app.ui.components.OneUiCard
import com.budscompanion.app.ui.components.SmartBatteryRow
import com.budscompanion.app.ui.theme.BatteryAmber
import com.budscompanion.app.ui.theme.BatteryGreen
import com.budscompanion.app.ui.theme.OneUiBlack
import com.budscompanion.app.ui.theme.OneUiBlue
import com.budscompanion.app.ui.theme.OneUiBorder
import com.budscompanion.app.ui.theme.OneUiSurface
import com.budscompanion.app.ui.theme.OneUiSurfaceElevated
import com.budscompanion.app.ui.theme.StatusWarningBg
import com.budscompanion.app.ui.theme.StatusWarningBorder
import com.budscompanion.app.ui.theme.TextPrimary
import com.budscompanion.app.ui.theme.TextSecondary

/**
 * Designed directly after the official Galaxy Wearable "Galaxy Buds2 Pro" home layout:
 * - Bold top title + Search icon
 * - Connected 3-circle Noise Control slider card (Active noise cancelling — Off — Ambient sound)
 * - Voice detect toggle pill card (with divider + switch)
 * - Touch controls toggle pill card (with divider + switch; tap label to remap)
 * - Grouped card: Earbuds settings, Find my earbuds, Tips and user manual
 * - Floating circular bottom switcher button (4-shape blue grid)
 */
@Composable
fun DashboardScreen(
    state: BudsUiState,
    onRequestPermissions: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSwitcherSheet: () -> Unit,
    onSelectNoiseMode: (NoiseControlMode) -> Unit,
    onAmbientLevelChange: (Int) -> Unit,
    onToggleAmbientPassThrough: () -> Unit,
    onOpenGattInspector: () -> Unit,
    onToggleVoiceDetect: (Boolean) -> Unit,
    onToggleTouchControls: (Boolean) -> Unit,
    onOpenTouchControls: () -> Unit,
    onOpenEarbudsSettings: () -> Unit,
    onOpenFindMyBuds: () -> Unit,
    onOpenTips: () -> Unit,
    onDismissBanner: () -> Unit
) {
    val isConnected = state.connectionStatus == com.budscompanion.app.data.ConnectionStatus.CONNECTED

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OneUiBlack)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 18.dp,
                bottom = 110.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top bar matching Screenshot 1
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 6.dp, top = 4.dp, bottom = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.activeDeviceName,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.4).sp,
                            color = TextPrimary
                        )
                        // Subtle compact battery line (never shows broken "Case 0%")
                        val batterySummary = if (state.battery.isSingleCombinedOnly) {
                            val bolt = if (state.battery.anyCharging) "⚡" else ""
                            "Battery $bolt${state.battery.combinedPercent}%"
                        } else {
                            buildList {
                                state.battery.effectiveLeft?.let {
                                    add("L ${if (state.battery.leftCharging) "⚡" else ""}$it%")
                                }
                                state.battery.effectiveRight?.let {
                                    add("R ${if (state.battery.rightCharging) "⚡" else ""}$it%")
                                }
                                state.battery.validCasePercent?.let {
                                    add("Case ${if (state.battery.caseCharging) "⚡" else ""}$it%")
                                }
                            }.joinToString(" • ")
                        }
                        Text(
                            text = when {
                                batterySummary.isNotEmpty() -> batterySummary
                                isConnected -> "Connected"
                                else -> "Tap bottom menu to connect"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isConnected) BatteryGreen else TextSecondary
                        )
                    }
                    IconButton(onClick = onOpenSearch) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search",
                            tint = TextPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }

            // Permissions banner when needed (Android 12+)
            if (!state.permissions.allCoreGranted) {
                item {
                    OneUiCard(
                        containerColor = StatusWarningBg,
                        borderColor = StatusWarningBorder
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Security,
                                contentDescription = null,
                                tint = BatteryAmber,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Permissions needed", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Grant Bluetooth & Location access for scanning, battery levels, and Find my earbuds.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = onRequestPermissions,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BatteryAmber,
                                contentColor = OneUiBlack
                            )
                        ) {
                            Text("Allow", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // Optional dismissible info banner
            state.statusBanner?.let { banner ->
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = OneUiSurfaceElevated,
                        border = BorderStroke(1.dp, OneUiBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = OneUiBlue,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = banner,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onDismissBanner) {
                                Text("OK", color = OneUiBlue)
                            }
                        }
                    }
                }
            }

            // Clean live battery card with charging indicators & smart case fallback
            if (state.battery.hasAnyReading) {
                item {
                    OneUiCard {
                        SmartBatteryRow(battery = state.battery)
                    }
                }
            }

            // 1. Connected 3-circle Noise Control Card (matches Screenshot 1)
            item {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = OneUiSurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 20.dp)
                    ) {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            // Horizontal track bar connecting the 3 circular buttons
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.70f)
                                    .padding(top = 24.dp)
                                    .height(7.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF2B2B30))
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                NoiseTrackNode(
                                    label = "Active noise\ncancelling",
                                    icon = Icons.Rounded.VolumeOff,
                                    selected = state.noiseMode == NoiseControlMode.ANC,
                                    onClick = { onSelectNoiseMode(NoiseControlMode.ANC) },
                                    modifier = Modifier.weight(1f)
                                )
                                NoiseTrackNode(
                                    label = "Off",
                                    icon = Icons.Rounded.NoiseControlOff,
                                    selected = state.noiseMode == NoiseControlMode.OFF,
                                    onClick = { onSelectNoiseMode(NoiseControlMode.OFF) },
                                    modifier = Modifier.weight(1f)
                                )
                                NoiseTrackNode(
                                    label = "Ambient\nsound",
                                    icon = Icons.Rounded.Hearing,
                                    selected = state.noiseMode == NoiseControlMode.AMBIENT,
                                    onClick = { onSelectNoiseMode(NoiseControlMode.AMBIENT) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        if (state.noiseMode == NoiseControlMode.AMBIENT) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Ambient sound volume", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    text = "${state.ambientLevel}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = OneUiBlue
                                )
                            }
                            Slider(
                                value = state.ambientLevel.toFloat(),
                                onValueChange = { onAmbientLevelChange(it.toInt()) },
                                valueRange = 0f..100f,
                                colors = SliderDefaults.colors(
                                    thumbColor = OneUiBlue,
                                    activeTrackColor = OneUiBlue,
                                    inactiveTrackColor = OneUiBorder
                                )
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(OneUiSurfaceElevated)
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Phone mic pass-through",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = if (state.ambientPassThroughActive) {
                                            "Streaming live mic → Bluetooth"
                                        } else {
                                            "Software ambient fallback via mic"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (state.ambientPassThroughActive) BatteryGreen else TextSecondary
                                    )
                                }
                                Switch(
                                    checked = state.ambientPassThroughActive,
                                    onCheckedChange = { onToggleAmbientPassThrough() },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = OneUiBlue,
                                        uncheckedThumbColor = Color(0xFF9C9CA6),
                                        uncheckedTrackColor = Color(0xFF323238),
                                        uncheckedBorderColor = Color.Transparent
                                    )
                                )
                            }
                            TextButton(
                                onClick = onOpenGattInspector,
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Text("Scan GATT for HW ANC", color = OneUiBlue, fontSize = 12.sp)
                            }
                        } else if (state.noiseMode == NoiseControlMode.ANC) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Generic earbuds may switch ANC on-stem only.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onOpenGattInspector) {
                                    Text("GATT Probe", color = OneUiBlue, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }

            // 2. Voice detect toggle pill card (matches Screenshot 1)
            item {
                OneUiTogglePillRow(
                    icon = Icons.Rounded.RecordVoiceOver,
                    iconBg = Color(0xFF473317),
                    iconTint = Color(0xFFECA243),
                    title = "Voice detect",
                    checked = state.voiceDetectEnabled,
                    onCheckedChange = onToggleVoiceDetect,
                    onRowClick = { onToggleVoiceDetect(!state.voiceDetectEnabled) }
                )
            }

            // 3. Touch controls toggle pill card (matches Screenshot 1)
            item {
                OneUiTogglePillRow(
                    icon = Icons.Rounded.TouchApp,
                    iconBg = Color(0xFF153D3B),
                    iconTint = Color(0xFF42C2B8),
                    title = "Touch controls",
                    checked = state.touchConfig.enabled,
                    onCheckedChange = onToggleTouchControls,
                    onRowClick = onOpenTouchControls
                )
            }

            // 4. Grouped Settings Card (Earbuds settings / Find my earbuds / Tips and user manual)
            item {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = OneUiSurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        GroupedMenuRow(
                            icon = Icons.Rounded.Settings,
                            iconBg = Color(0xFFF6C244),
                            iconTint = Color(0xFFFFFFFF),
                            title = "Earbuds settings",
                            onClick = onOpenEarbudsSettings
                        )
                        HorizontalDivider(
                            color = Color(0xFF2B2B31),
                            thickness = 0.8.dp,
                            modifier = Modifier.padding(start = 66.dp, end = 20.dp)
                        )
                        GroupedMenuRow(
                            icon = Icons.Rounded.SpatialTracking,
                            iconBg = Color(0xFF6B538F),
                            iconTint = Color(0xFFE7DAFF),
                            title = "Find my earbuds",
                            onClick = onOpenFindMyBuds
                        )
                        HorizontalDivider(
                            color = Color(0xFF2B2B31),
                            thickness = 0.8.dp,
                            modifier = Modifier.padding(start = 66.dp, end = 20.dp)
                        )
                        GroupedMenuRow(
                            icon = Icons.Rounded.Lightbulb,
                            iconBg = Color(0xFFF7B94B),
                            iconTint = Color(0xFFFFFFFF),
                            title = "Tips and user manual",
                            onClick = onOpenTips
                        )
                    }
                }
            }
        }

        // Bottom floating circular 4-shape grid button (matches Screenshot 1)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 26.dp)
                .size(62.dp)
                .clip(CircleShape)
                .background(Color(0xFF252529))
                .clickable(onClick = onOpenSwitcherSheet),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(26.dp)) {
                val stroke = Stroke(width = 3.2f)
                val w = size.width
                val h = size.height
                val cell = w * 0.37f
                val gap = w * 0.26f

                // Top-left square
                drawRoundRect(
                    color = OneUiBlue,
                    topLeft = Offset(0f, 0f),
                    size = Size(cell, cell),
                    cornerRadius = CornerRadius(4f, 4f),
                    style = stroke
                )
                // Top-right circle
                drawCircle(
                    color = OneUiBlue,
                    radius = cell / 2f,
                    center = Offset(cell + gap + cell / 2f, cell / 2f),
                    style = stroke
                )
                // Bottom-left diamond/square
                drawRoundRect(
                    color = OneUiBlue,
                    topLeft = Offset(0f, cell + gap),
                    size = Size(cell, cell),
                    cornerRadius = CornerRadius(4f, 4f),
                    style = stroke
                )
                // Bottom-right circle
                drawCircle(
                    color = OneUiBlue,
                    radius = cell / 2f,
                    center = Offset(cell + gap + cell / 2f, cell + gap + cell / 2f),
                    style = stroke
                )
            }
        }
    }
}

@Composable
private fun NoiseTrackNode(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val circleColor = if (selected) Color(0xFF334966) else Color(0xFF3A3A40)
    val iconColor = if (selected) Color(0xFF8AB8F8) else Color(0xFFA0A0A8)
    val textColor = if (selected) OneUiBlue else Color(0xFF8F8F98)

    Column(
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(circleColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconColor,
                modifier = Modifier.size(26.dp)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = label,
            fontSize = 13.sp,
            lineHeight = 16.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = textColor,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun OneUiTogglePillRow(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onRowClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = OneUiSurface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onRowClick)
                .padding(start = 18.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Text(
                text = title,
                fontSize = 17.sp,
                fontWeight = FontWeight.Normal,
                color = if (checked) TextPrimary else Color(0xFF9C9CA5),
                modifier = Modifier.weight(1f)
            )
            // Vertical One UI divider before switch
            Box(
                modifier = Modifier
                    .padding(horizontal = 14.dp)
                    .width(1.dp)
                    .height(22.dp)
                    .background(Color(0xFF33333A))
            )
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = OneUiBlue,
                    uncheckedThumbColor = Color(0xFF9C9CA6),
                    uncheckedTrackColor = Color(0xFF323238),
                    uncheckedBorderColor = Color.Transparent
                )
            )
        }
    }
}

@Composable
private fun GroupedMenuRow(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = iconTint,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = title,
            fontSize = 17.sp,
            fontWeight = FontWeight.Normal,
            color = TextPrimary
        )
    }
}
