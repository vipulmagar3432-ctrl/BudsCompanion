package com.budscompanion.app.ui.components

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.budscompanion.app.data.ConnectionStatus
import com.budscompanion.app.data.DiscoveredDevice
import com.budscompanion.app.ui.theme.BatteryGreen
import com.budscompanion.app.ui.theme.OneUiBlue
import com.budscompanion.app.ui.theme.TextPrimary
import com.budscompanion.app.ui.theme.TextSecondary

/**
 * Matches the Galaxy Wearable bottom sheet switcher triggered by the floating 4-shape button.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WearableSwitcherSheet(
    activeDeviceName: String,
    activeDeviceAddress: String?,
    connectionStatus: ConnectionStatus,
    pairedDevices: List<DiscoveredDevice>,
    samplePreviewMode: Boolean,
    autoPopupEnabled: Boolean,
    onDismiss: () -> Unit,
    onAddDeviceClick: () -> Unit,
    onSelectDevice: (DiscoveredDevice) -> Unit,
    onPreviewPopup: () -> Unit,
    onRefreshBattery: () -> Unit,
    onOpenGattInspector: () -> Unit,
    onToggleSampleMode: (Boolean) -> Unit,
    onToggleAutoPopup: (Boolean) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var menuExpanded by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF1E1E22),
        contentColor = TextPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .width(38.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFF56565E))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 32.dp)
        ) {
            // Header row: "Galaxy Wearable"   +   ⋮
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Galaxy Wearable",
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        onDismiss()
                        onAddDeviceClick()
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add new device",
                            tint = TextPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "More options",
                                tint = TextPrimary
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Preview Pop-up Card") },
                                onClick = {
                                    menuExpanded = false
                                    onDismiss()
                                    onPreviewPopup()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Refresh Battery & GATT") },
                                onClick = {
                                    menuExpanded = false
                                    onRefreshBattery()
                                    onDismiss()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("GATT Service Inspector") },
                                onClick = {
                                    menuExpanded = false
                                    onDismiss()
                                    onOpenGattInspector()
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(if (autoPopupEnabled) "Disable Auto Pop-up" else "Enable Auto Pop-up")
                                },
                                onClick = {
                                    menuExpanded = false
                                    onToggleAutoPopup(!autoPopupEnabled)
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(if (samplePreviewMode) "Turn off Sample Mode" else "Turn on Sample Mode")
                                },
                                onClick = {
                                    menuExpanded = false
                                    onToggleSampleMode(!samplePreviewMode)
                                }
                            )
                        }
                    }
                }
            }

            // Active / primary earbuds pill row (matches screenshot 2)
            SwitcherDevicePill(
                name = activeDeviceName,
                subtitle = when {
                    samplePreviewMode && activeDeviceAddress == null -> "Sample preview active"
                    connectionStatus == ConnectionStatus.CONNECTED -> "Connected"
                    connectionStatus == ConnectionStatus.CONNECTING -> "Connecting..."
                    else -> "Tap to scan or connect"
                },
                isConnected = connectionStatus == ConnectionStatus.CONNECTED,
                onClick = {
                    onDismiss()
                    if (activeDeviceAddress == null) onAddDeviceClick()
                }
            )

            // Additional paired audio devices (if user has multiple pairs)
            val others = pairedDevices.filter {
                it.isAudioDevice && it.address != activeDeviceAddress
            }.take(4)

            if (others.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                others.forEach { device ->
                    Spacer(modifier = Modifier.height(8.dp))
                    SwitcherDevicePill(
                        name = device.name,
                        subtitle = "Paired • ${device.address}",
                        isConnected = false,
                        onClick = {
                            onSelectDevice(device)
                            onDismiss()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SwitcherDevicePill(
    name: String,
    subtitle: String,
    isConnected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFF28282E))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Minimal dual-bud outline icon matching Galaxy Wearable sheet
        Canvas(modifier = Modifier.size(28.dp)) {
            val stroke = Stroke(width = 2.6f)
            val color = if (isConnected) OneUiBlue else Color(0xFF4A78B8)
            drawCircle(
                color = color,
                radius = size.minDimension * 0.28f,
                center = Offset(size.width * 0.42f, size.height * 0.50f),
                style = stroke
            )
            drawCircle(
                color = color.copy(alpha = 0.72f),
                radius = size.minDimension * 0.24f,
                center = Offset(size.width * 0.66f, size.height * 0.52f),
                style = stroke
            )
        }
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
                color = if (isConnected) TextPrimary else Color(0xFFC2C2CB)
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (isConnected) BatteryGreen else TextSecondary
            )
        }
    }
}
