package com.habital.app.ui.audio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.habital.app.data.audio.AmbientMixState
import com.habital.app.data.audio.AmbientPreset
import com.habital.app.domain.model.ThemeMode
import com.habital.app.ui.theme.HabitalTheme
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AmbientMixerSheet(
    state: AmbientMixState,
    onDismiss: () -> Unit,
    onStateChange: (AmbientMixState) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        AmbientMixerContent(
            state = state,
            onDismiss = onDismiss,
            onStateChange = onStateChange,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AmbientMixerContent(
    state: AmbientMixState,
    onDismiss: () -> Unit,
    onStateChange: (AmbientMixState) -> Unit,
    modifier: Modifier = Modifier,
) {
    val activePreset = state.matchingPreset()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Ambient audio",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Generated locally in real time. Adds 0 KB of audio files.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = state.enabled,
                onCheckedChange = { enabled ->
                    val next = if (enabled && !state.hasActiveAudio) {
                        AmbientMixState.fromPreset(AmbientPreset.QUIET_CAMP)
                    } else {
                        state.copy(enabled = enabled)
                    }
                    onStateChange(next)
                },
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Presets",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                AmbientPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = activePreset == preset,
                        onClick = { onStateChange(AmbientMixState.fromPreset(preset)) },
                        label = { Text(preset.label) },
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            AmbientSliderRow(
                label = "Rain",
                value = state.rain,
                onValueChange = { onStateChange(state.copy(rain = it, enabled = it > 0f || state.enabled).clamped()) },
            )
            AmbientSliderRow(
                label = "Wind",
                value = state.wind,
                onValueChange = { onStateChange(state.copy(wind = it, enabled = it > 0f || state.enabled).clamped()) },
            )
            AmbientSliderRow(
                label = "Campfire",
                value = state.campfire,
                onValueChange = { onStateChange(state.copy(campfire = it, enabled = it > 0f || state.enabled).clamped()) },
            )
            AmbientSliderRow(
                label = "Night Crickets",
                value = state.crickets,
                onValueChange = { onStateChange(state.copy(crickets = it, enabled = it > 0f || state.enabled).clamped()) },
            )
            AmbientSliderRow(
                label = "Soft Waves",
                value = state.waves,
                onValueChange = { onStateChange(state.copy(waves = it, enabled = it > 0f || state.enabled).clamped()) },
            )
            AmbientSliderRow(
                label = "Distant Thunder",
                value = state.thunder,
                onValueChange = { onStateChange(state.copy(thunder = it, enabled = it > 0f || state.enabled).clamped()) },
            )
            AmbientSliderRow(
                label = "Mountain Stream",
                value = state.stream,
                onValueChange = { onStateChange(state.copy(stream = it, enabled = it > 0f || state.enabled).clamped()) },
            )
            AmbientSliderRow(
                label = "Soft Chimes",
                value = state.chimes,
                onValueChange = { onStateChange(state.copy(chimes = it, enabled = it > 0f || state.enabled).clamped()) },
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        }
    }
}

@Composable
private fun AmbientSliderRow(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            val perceptualPct = (AmbientMixState.perceptualGain(value) * 100f).roundToInt()
            Text(
                text = "${(value * 100f).roundToInt()}% (gain $perceptualPct%)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = 0f..1f,
        )
    }
}

@Preview(showBackground = true, name = "Ambient Mixer Light")
@Composable
private fun AmbientMixerLightPreview() {
    HabitalTheme(themeMode = ThemeMode.LIGHT) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            AmbientMixerContent(
                state = AmbientMixState.fromPreset(AmbientPreset.QUIET_CAMP),
                onDismiss = {},
                onStateChange = {},
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}

@Preview(showBackground = true, name = "Ambient Mixer Dark")
@Composable
private fun AmbientMixerDarkPreview() {
    HabitalTheme(themeMode = ThemeMode.DARK) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            AmbientMixerContent(
                state = AmbientMixState.fromPreset(AmbientPreset.RAINY_WATCH),
                onDismiss = {},
                onStateChange = {},
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}
