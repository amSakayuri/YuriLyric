package cn.amsakayuri.music.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import yurilyric.shared.generated.resources.Res
import yurilyric.shared.generated.resources.lucide_sliders_horizontal

@Composable
internal fun PlaybackEffectsButton(effects: AudioEffects, onAction: (PlaybackAction) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        val label = "音效：${effects.preset.label}"
        PlaybackTooltip(label, enabled = !expanded) {
            PlaybackIconButton(
                icon = Res.drawable.lucide_sliders_horizontal,
                label = label,
                onClick = { expanded = true },
                active = effects.preset != AudioEffectPreset.Original,
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            offset = DpOffset(0.dp, (-24).dp),
            modifier = Modifier.width(416.dp).heightIn(max = 460.dp),
            shape = RoundedCornerShape(14.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("音效", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { onAction(PlaybackAction.ResetEqualizer) }) { Text("重置") }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (preset in AudioEffectPreset.entries) {
                        FilterChip(
                            selected = effects.preset == preset,
                            onClick = { onAction(PlaybackAction.SetEffectPreset(preset)) },
                            label = { Text(preset.label) },
                        )
                    }
                }
                val gains = effects.gains
                val half = EqualizerFrequencies.size / 2
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    for (indices in listOf(0 until half, half until EqualizerFrequencies.size)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (index in indices) {
                                val frequency = EqualizerFrequencies[index]
                                val label = if (frequency >= 1000) "${frequency / 1000} kHz" else "$frequency Hz"
                                EqualizerBandSlider(label, gains[index]) {
                                    onAction(PlaybackAction.SetEqualizerBand(index, it))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EqualizerBandSlider(frequency: String, gain: Int, change: (Int) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(frequency, style = MaterialTheme.typography.labelMedium)
            Text("${if (gain > 0) "+" else ""}$gain dB", style = MaterialTheme.typography.labelMedium)
        }
        Slider(
            value = gain.toFloat(),
            onValueChange = { change(it.roundToInt()) },
            modifier = Modifier.height(34.dp).semantics { contentDescription = frequency },
            valueRange = EqualizerGainRange.first.toFloat()..EqualizerGainRange.last.toFloat(),
            steps = EqualizerGainRange.last - EqualizerGainRange.first - 1,
        )
    }
}
