package com.budscompanion.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.budscompanion.app.data.BatteryState
import com.budscompanion.app.data.BudColorTheme
import com.budscompanion.app.ui.theme.BatteryGreen
import com.budscompanion.app.ui.theme.OneUiBlack
import com.budscompanion.app.ui.theme.OneUiBlue
import com.budscompanion.app.ui.theme.OneUiBorder
import com.budscompanion.app.ui.theme.OneUiSurfaceElevated
import com.budscompanion.app.ui.theme.TextPrimary
import com.budscompanion.app.ui.theme.TextSecondary

/**
 * Galaxy Wearable-inspired Auto Pop-up card shown whenever earbuds connect.
 */
@Composable
fun ConnectionPopupDialog(
    deviceName: String,
    battery: BatteryState,
    colorTheme: BudColorTheme,
    isConnected: Boolean,
    onDismiss: () -> Unit,
    onOpenControls: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(30.dp),
            color = OneUiSurfaceElevated,
            border = BorderStroke(1.dp, OneUiBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                StatusPill(
                    label = if (isConnected) "Connected" else "Ready to Connect",
                    dotColor = if (isConnected) BatteryGreen else OneUiBlue
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = deviceName,
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Source: ${battery.source.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                Spacer(modifier = Modifier.height(8.dp))
                BudsHeroIllustration(
                    colorTheme = colorTheme,
                    isConnected = isConnected,
                    size = 148.dp
                )

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BatteryBadge(
                        label = "LEFT",
                        percent = battery.effectiveLeft,
                        modifier = Modifier.weight(1f)
                    )
                    BatteryBadge(
                        label = "RIGHT",
                        percent = battery.effectiveRight,
                        modifier = Modifier.weight(1f)
                    )
                    BatteryBadge(
                        label = "CASE",
                        percent = battery.casePercent,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Close", color = TextSecondary)
                    }
                    Button(
                        onClick = onOpenControls,
                        modifier = Modifier.weight(1.4f),
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = OneUiBlue,
                            contentColor = OneUiBlack
                        )
                    ) {
                        Text("Open Controls", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
