package com.budscompanion.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.budscompanion.app.ui.theme.OneUiBlue
import com.budscompanion.app.ui.theme.OneUiBorder
import com.budscompanion.app.ui.theme.OneUiSurfaceElevated
import com.budscompanion.app.ui.theme.TextPrimary
import com.budscompanion.app.ui.theme.TextSecondary

enum class SearchTarget {
    NOISE_CONTROLS,
    VOICE_DETECT,
    TOUCH_CONTROLS,
    EQUALIZER,
    EARBUDS_SETTINGS,
    FIND_MY_EARBUDS,
    TIPS_AND_MANUAL,
    DEVICE_SCANNER,
    GATT_INSPECTOR
}

private data class SearchEntry(
    val title: String,
    val subtitle: String,
    val target: SearchTarget
)

@Composable
fun FeatureSearchDialog(
    onDismiss: () -> Unit,
    onSelect: (SearchTarget) -> Unit
) {
    val allEntries = remember {
        listOf(
            SearchEntry("Active noise cancelling", "Noise controls • ANC / Off / Ambient", SearchTarget.NOISE_CONTROLS),
            SearchEntry("Voice detect", "Conversation awareness toggle", SearchTarget.VOICE_DETECT),
            SearchEntry("Touch controls", "Remap single, double, triple & long press", SearchTarget.TOUCH_CONTROLS),
            SearchEntry("Equalizer", "5-band EQ, presets & Bass Boost", SearchTarget.EQUALIZER),
            SearchEntry("Earbuds settings", "Battery, pop-up, colorway & preview mode", SearchTarget.EARBUDS_SETTINGS),
            SearchEntry("Find my earbuds", "Last disconnected location & Ring chirp", SearchTarget.FIND_MY_EARBUDS),
            SearchEntry("Tips and user manual", "Pairing, battery fallback & replica tips", SearchTarget.TIPS_AND_MANUAL),
            SearchEntry("Connect / Scan Bluetooth", "Pair Classic BT & BLE earbuds", SearchTarget.DEVICE_SCANNER),
            SearchEntry("GATT Service Inspector", "Inspect Bluetooth UUIDs & battery service", SearchTarget.GATT_INSPECTOR)
        )
    }

    var query by remember { mutableStateOf("") }
    val filtered = remember(query) {
        if (query.isBlank()) allEntries
        else allEntries.filter {
            it.title.contains(query, ignoreCase = true) ||
                it.subtitle.contains(query, ignoreCase = true)
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = OneUiSurfaceElevated,
            border = BorderStroke(1.dp, OneUiBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search features...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = OneUiBlue) },
                    singleLine = true,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    filtered.take(6).forEach { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onDismiss()
                                    onSelect(entry.target)
                                }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(entry.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(entry.subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                        }
                    }
                    if (filtered.isEmpty()) {
                        Text(
                            text = "No matching features found.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Close", color = OneUiBlue)
                }
            }
        }
    }
}
