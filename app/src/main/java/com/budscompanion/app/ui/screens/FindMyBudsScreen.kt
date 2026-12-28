package com.budscompanion.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.budscompanion.app.data.LastKnownLocation
import com.budscompanion.app.ui.components.OneUiCard
import com.budscompanion.app.ui.components.StatusPill
import com.budscompanion.app.ui.theme.BatteryAmber
import com.budscompanion.app.ui.theme.BatteryGreen
import com.budscompanion.app.ui.theme.BatteryRed
import com.budscompanion.app.ui.theme.OneUiBlack
import com.budscompanion.app.ui.theme.OneUiBlue
import com.budscompanion.app.ui.theme.OneUiBorder
import com.budscompanion.app.ui.theme.OneUiSurfaceElevated
import com.budscompanion.app.ui.theme.StatusWarningBg
import com.budscompanion.app.ui.theme.TextPrimary
import com.budscompanion.app.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FindMyBudsScreen(
    deviceName: String,
    lastLocation: LastKnownLocation?,
    isRinging: Boolean,
    bluetoothOutputActive: Boolean,
    activeOutputName: String,
    onBack: () -> Unit,
    onToggleRing: () -> Unit,
    onSaveLocationNow: () -> Unit,
    onRefreshAudioRoute: () -> Unit
) {
    val context = LocalContext.current
    val infiniteTransition = rememberInfiniteTransition(label = "sonar")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse"
    )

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
                Text("Find My Earbuds", style = MaterialTheme.typography.headlineSmall)
            }
        }

        // Radar Map Preview Card
        item {
            OneUiCard {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF0E141F)),
                    contentAlignment = Alignment.Center
                ) {
                    // Subtle grid + sonar rings
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        val center = Offset(w / 2f, h / 2f)

                        // Dark map street-style grid lines
                        val gridColor = Color(0xFF1D2940)
                        for (i in 1..5) {
                            val x = w * (i / 6f)
                            drawLine(gridColor, Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
                        }
                        for (i in 1..3) {
                            val y = h * (i / 4f)
                            drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                        }

                        // Accuracy halo
                        drawCircle(
                            color = (if (isRinging) BatteryRed else OneUiBlue).copy(alpha = 0.12f),
                            radius = h * 0.34f,
                            center = center
                        )
                        drawCircle(
                            color = (if (isRinging) BatteryRed else OneUiBlue).copy(alpha = 0.35f),
                            radius = h * 0.34f,
                            center = center,
                            style = Stroke(width = 1.5f)
                        )

                        if (isRinging) {
                            drawCircle(
                                color = BatteryRed.copy(alpha = (1f - pulse) * 0.7f),
                                radius = h * (0.14f + 0.38f * pulse),
                                center = center,
                                style = Stroke(width = 4f)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(if (isRinging) BatteryRed else OneUiBlue),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isRinging) Icons.Rounded.NotificationsActive else Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = OneUiBlack,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (lastLocation != null) {
                    val formattedTime = remember(lastLocation.timestampMillis) {
                        SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
                            .format(Date(lastLocation.timestampMillis))
                    }
                    Text("Last disconnected location", style = MaterialTheme.typography.labelSmall, color = OneUiBlue)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(lastLocation.address, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = String.format(
                            Locale.US,
                            "%.5f, %.5f • ±%.0fm • %s",
                            lastLocation.latitude,
                            lastLocation.longitude,
                            lastLocation.accuracyMeters,
                            formattedTime
                        ),
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    Text("No disconnected location saved yet", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "When your earbuds disconnect, their last known GPS location & address are saved here automatically.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onSaveLocationNow,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save Pin")
                    }
                    Button(
                        onClick = {
                            lastLocation?.let { loc ->
                                val geoUri = Uri.parse(
                                    "geo:${loc.latitude},${loc.longitude}?q=${loc.latitude},${loc.longitude}(${Uri.encode(loc.deviceName)})"
                                )
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, geoUri))
                                }
                            }
                        },
                        enabled = lastLocation != null,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = OneUiBlue,
                            contentColor = OneUiBlack
                        )
                    ) {
                        Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open Map", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // High-frequency Ring card
        item {
            OneUiCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Ring Earbuds", style = MaterialTheme.typography.titleLarge)
                    StatusPill(
                        label = if (bluetoothOutputActive) "BT Audio Ready" else "Phone Speaker",
                        dotColor = if (bluetoothOutputActive) BatteryGreen else BatteryAmber
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Headphones, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                    Text("Active output: $activeOutputName", style = MaterialTheme.typography.bodySmall)
                    Text(
                        text = "• Refresh",
                        style = MaterialTheme.typography.labelMedium,
                        color = OneUiBlue,
                        modifier = Modifier
                            .padding(start = 4.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(OneUiSurfaceElevated)
                            .clickable(onClick = onRefreshAudioRoute)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(StatusWarningBg)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = BatteryAmber, modifier = Modifier.size(20.dp))
                    Text(
                        text = "Remove earbuds from your ears before ringing! Plays a loud high-frequency chirp (2.8–3.5 kHz) and temporarily raises volume.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = {
                        onRefreshAudioRoute()
                        onToggleRing()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isRinging) BatteryRed else BatteryGreen,
                        contentColor = OneUiBlack
                    )
                ) {
                    Icon(
                        imageVector = if (isRinging) Icons.Rounded.Stop else Icons.Rounded.NotificationsActive,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isRinging) "Stop Ringing" else "Start Ringing ($deviceName)",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
