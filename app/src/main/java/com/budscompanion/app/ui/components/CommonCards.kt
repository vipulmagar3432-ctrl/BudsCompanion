package com.budscompanion.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.budscompanion.app.data.BatteryState
import com.budscompanion.app.ui.theme.BatteryAmber
import com.budscompanion.app.ui.theme.BatteryGreen
import com.budscompanion.app.ui.theme.BatteryRed
import com.budscompanion.app.ui.theme.OneUiBorder
import com.budscompanion.app.ui.theme.OneUiSurface
import com.budscompanion.app.ui.theme.OneUiSurfaceElevated
import com.budscompanion.app.ui.theme.TextPrimary
import com.budscompanion.app.ui.theme.TextSecondary

@Composable
fun OneUiCard(
    modifier: Modifier = Modifier,
    containerColor: Color = OneUiSurface,
    borderColor: Color = OneUiBorder,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            content = content
        )
    }
}

@Composable
fun BatteryBadge(
    label: String,
    percent: Int?,
    isCharging: Boolean = false,
    modifier: Modifier = Modifier
) {
    // Discharging: clean white/grey bar (red below 20%). Charging: green-tinted bar + animated green bolt.
    val barColor = when {
        percent == null -> Color(0xFF454550)
        isCharging -> BatteryGreen
        percent < 20 -> BatteryRed
        else -> Color(0xFFDADAE2)
    }

    val pulseTransition = rememberInfiniteTransition(label = "charge_bolt")
    val boltAlpha by pulseTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bolt_alpha"
    )
    val boltScale by pulseTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bolt_scale"
    )

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (isCharging) BatteryGreen.copy(alpha = 0.08f) else OneUiSurfaceElevated)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (isCharging) BatteryGreen else TextSecondary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = if (percent != null) "$percent%" else "--",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = if (percent != null) TextPrimary else TextSecondary
        )
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(CircleShape)
                .background(if (isCharging) BatteryGreen.copy(alpha = 0.22f) else Color(0xFF2D2D36))
        ) {
            if (percent != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth((percent / 100f).coerceIn(0.05f, 1f))
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(barColor)
                )
            }
        }
        // Real green animated lightning bolt directly beneath the battery bar ONLY when charging is true
        if (isCharging) {
            Spacer(modifier = Modifier.height(4.dp))
            Icon(
                imageVector = Icons.Rounded.Bolt,
                contentDescription = "Charging",
                tint = BatteryGreen,
                modifier = Modifier
                    .size(16.dp)
                    .scale(boltScale)
                    .alpha(boltAlpha)
            )
        }
    }
}

/**
 * Smart Battery Row shared between DashboardScreen, ConnectionPopupDialog, and EarbudsSettingsScreen.
 * Hides empty "Case 0%" labels and falls back to a clean single bar when hardware only reports one level.
 */
@Composable
fun SmartBatteryRow(
    battery: BatteryState,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        when {
            battery.isSingleCombinedOnly -> {
                BatteryBadge(
                    label = "BATTERY",
                    percent = battery.combinedPercent,
                    isCharging = battery.anyCharging,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Case battery not broadcast by hardware",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
            }
            battery.hasSeparateBuds || battery.hasSeparateCase -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BatteryBadge(
                        label = "LEFT",
                        percent = battery.effectiveLeft,
                        isCharging = battery.leftCharging,
                        modifier = Modifier.weight(1f)
                    )
                    BatteryBadge(
                        label = "RIGHT",
                        percent = battery.effectiveRight,
                        isCharging = battery.rightCharging,
                        modifier = Modifier.weight(1f)
                    )
                    battery.validCasePercent?.let { casePct ->
                        BatteryBadge(
                            label = if (battery.isManualCaseOverride) "CASE*" else "CASE",
                            percent = casePct,
                            isCharging = battery.caseCharging,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (!battery.hasSeparateCase) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Case battery not broadcast by hardware",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
            else -> {
                Text(
                    text = "Battery not reported yet",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
    }
}

@Composable
fun QuickFeatureTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = OneUiSurface,
        border = BorderStroke(1.dp, OneUiBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(21.dp)
                )
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
fun StatusPill(
    label: String,
    dotColor: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(dotColor.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = dotColor
        )
    }
}
