package com.budscompanion.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.budscompanion.app.data.EqPreset
import com.budscompanion.app.data.EqualizerState
import com.budscompanion.app.ui.components.OneUiCard
import com.budscompanion.app.ui.theme.BoraPurple
import com.budscompanion.app.ui.theme.OneUiBlack
import com.budscompanion.app.ui.theme.OneUiBlue
import com.budscompanion.app.ui.theme.OneUiBorder
import com.budscompanion.app.ui.theme.OneUiSurfaceElevated
import com.budscompanion.app.ui.theme.TextPrimary
import com.budscompanion.app.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EqualizerScreen(
    eqState: EqualizerState,
    formatDb: (Float) -> String,
    onBack: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onReattach: () -> Unit,
    onSelectPreset: (EqPreset) -> Unit,
    onBandLevelChange: (Int, Float) -> Unit,
    onBassBoostChange: (Int) -> Unit
) {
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Rounded.ArrowBackIosNew, contentDescription = "Back", tint = TextPrimary)
                    }
                    Text("Equalizer", style = MaterialTheme.typography.headlineSmall)
                }
                Switch(checked = eqState.isEnabled, onCheckedChange = onToggleEnabled)
            }
        }

        // Preset selector card
        item {
            OneUiCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Sound Modes", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = onReattach) {
                        Text(
                            text = if (eqState.isAvailable) "Re-attach" else "Re-attach EQ",
                            color = OneUiBlue
                        )
                    }
                }
                Text(eqState.statusNote, style = MaterialTheme.typography.bodySmall)
                Spacer(modifier = Modifier.height(12.dp))

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EqPreset.entries.forEach { preset ->
                        val selected = preset == eqState.preset
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (selected) OneUiBlue else OneUiSurfaceElevated,
                            border = BorderStroke(1.dp, if (selected) OneUiBlue else OneUiBorder),
                            modifier = Modifier.clickable { onSelectPreset(preset) }
                        ) {
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) OneUiBlack else TextPrimary,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
            }
        }

        // 5-band graphic equalizer card
        item {
            OneUiCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("5-Band Graphic EQ", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = eqState.preset.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = OneUiBlue
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    eqState.bands.forEach { band ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = formatDb(band.normalizedLevel),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.weight(1f)
                            ) {
                                Slider(
                                    value = band.normalizedLevel,
                                    onValueChange = { onBandLevelChange(band.index, it) },
                                    enabled = eqState.isEnabled,
                                    colors = SliderDefaults.colors(
                                        thumbColor = OneUiBlue,
                                        activeTrackColor = OneUiBlue,
                                        inactiveTrackColor = OneUiBorder
                                    ),
                                    modifier = Modifier
                                        .graphicsLayer {
                                            rotationZ = 270f
                                            transformOrigin = TransformOrigin(0.5f, 0.5f)
                                        }
                                        .layout { measurable, constraints ->
                                            val placeable = measurable.measure(
                                                Constraints(
                                                    minWidth = constraints.minHeight,
                                                    maxWidth = constraints.maxHeight,
                                                    minHeight = constraints.minWidth,
                                                    maxHeight = constraints.maxWidth
                                                )
                                            )
                                            layout(placeable.height, placeable.width) {
                                                placeable.place(
                                                    -(placeable.width - placeable.height) / 2,
                                                    -(placeable.height - placeable.width) / 2
                                                )
                                            }
                                        }
                                        .width(150.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = band.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        }

        // Bass Boost Card
        item {
            OneUiCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Bass Boost", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Extra low-end punch via Android BassBoost DSP",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Text(
                        text = "${(eqState.bassBoostStrength / 10)}%",
                        style = MaterialTheme.typography.titleMedium,
                        color = BoraPurple
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Slider(
                    value = eqState.bassBoostStrength.toFloat(),
                    onValueChange = { onBassBoostChange(it.toInt()) },
                    valueRange = 0f..1000f,
                    enabled = eqState.isEnabled,
                    colors = SliderDefaults.colors(
                        thumbColor = BoraPurple,
                        activeTrackColor = BoraPurple,
                        inactiveTrackColor = OneUiBorder
                    )
                )
            }
        }
    }
}
