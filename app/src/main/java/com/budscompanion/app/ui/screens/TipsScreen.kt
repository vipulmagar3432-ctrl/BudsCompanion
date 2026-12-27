package com.budscompanion.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.budscompanion.app.ui.components.OneUiCard
import com.budscompanion.app.ui.theme.BatteryAmber
import com.budscompanion.app.ui.theme.BatteryGreen
import com.budscompanion.app.ui.theme.BoraPurple
import com.budscompanion.app.ui.theme.OneUiBlack
import com.budscompanion.app.ui.theme.OneUiBlue

@Composable
fun TipsScreen(onBack: () -> Unit) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(OneUiBlack),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Rounded.ArrowBackIosNew, contentDescription = "Back", tint = Color(0xFFF4F4F6))
                }
                Text("Tips and user manual", style = MaterialTheme.typography.headlineSmall)
            }
        }

        item {
            TipCard(
                icon = Icons.Rounded.Bluetooth,
                tint = OneUiBlue,
                title = "Pairing replica earbuds",
                body = "Open the charging case lid with both earbuds inside. Tap the bottom circular switcher button → '+' to scan Classic Bluetooth and BLE devices simultaneously."
            )
        }
        item {
            TipCard(
                icon = Icons.Rounded.BatteryChargingFull,
                tint = BatteryGreen,
                title = "How battery levels work",
                body = "The app tries BLE GATT Battery Service (0x180F) first, then Android Bluetooth metadata and battery broadcasts. Many replica chips only report one combined battery percentage instead of separate L/R/Case values."
            )
        }
        item {
            TipCard(
                icon = Icons.Rounded.Hearing,
                tint = BatteryAmber,
                title = "ANC, Ambient & Voice detect",
                body = "Generic earbuds usually switch ANC/Ambient internally via stem touch-and-hold rather than Bluetooth GATT commands. Use the GATT Service Inspector under Earbuds settings to check what your earbuds expose."
            )
        }
        item {
            TipCard(
                icon = Icons.Rounded.TouchApp,
                tint = Color(0xFF42C2B8),
                title = "Touch control remapping",
                body = "Turn on Touch controls to start the MediaSession listener. Single, double, triple, and long presses are intercepted over standard AVRCP media buttons. Some replicas send NEXT/PREV directly from firmware."
            )
        }
        item {
            TipCard(
                icon = Icons.Rounded.NotificationsActive,
                tint = BoraPurple,
                title = "Find my earbuds safety",
                body = "Always remove earbuds from your ears before ringing! The locator plays a loud 2.6–3.8 kHz pulsed chirp and temporarily raises media volume. Disconnect locations are saved automatically when Location permission is granted."
            )
        }
    }
}

@Composable
private fun TipCard(
    icon: ImageVector,
    tint: Color,
    title: String,
    body: String
) {
    OneUiCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Text(title, style = MaterialTheme.typography.titleMedium)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium)
    }
}
