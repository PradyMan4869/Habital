package com.habital.app.ui.srhi

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.habital.app.domain.model.SrhiInstrument
import com.habital.app.domain.model.ThemeMode
import com.habital.app.domain.srhi.SrhiPrompt
import com.habital.app.domain.srhi.SrhiScorer
import com.habital.app.ui.theme.HabitalTheme
import com.habital.app.ui.theme.HabitalThemeTokens
import kotlin.math.roundToInt

private val LikertLabels = listOf(
    1 to "Strongly disagree",
    2 to "Disagree",
    3 to "Neutral",
    4 to "Agree",
    5 to "Strongly agree",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SrhiCheckInSheet(
    habitTitle: String,
    instrument: SrhiInstrument,
    onDismiss: () -> Unit,
    onSave: (scores: List<Int>, normalizedPercent: Double) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        SrhiCheckInContent(
            habitTitle = habitTitle,
            instrument = instrument,
            onDismiss = onDismiss,
            onSave = onSave,
        )
    }
}

@Composable
internal fun SrhiCheckInContent(
    habitTitle: String,
    instrument: SrhiInstrument,
    onDismiss: () -> Unit,
    onSave: (scores: List<Int>, normalizedPercent: Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    val prompts = remember(instrument) { SrhiScorer.promptsFor(instrument) }
    val answers = remember(instrument) {
        mutableStateListOf<Int?>().apply {
            repeat(prompts.size) { add(null) }
        }
    }

    val answeredCount = answers.count { it != null }
    val allAnswered = answeredCount == prompts.size
    val progress = if (prompts.isEmpty()) 0f else answeredCount.toFloat() / prompts.size.toFloat()
    val previewScore = if (allAnswered) {
        SrhiScorer.score(answers.filterNotNull(), instrument).roundToInt()
    } else {
        null
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
    ) {
        Text(
            text = if (instrument == SrhiInstrument.SRBAI_4) {
                "Quick habit check"
            } else {
                "Full habit check"
            },
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = habitTitle,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Rate how true each statement feels today. Scale runs from 1 (strongly disagree) to 5 (strongly agree).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "$answeredCount of ${prompts.size} answered",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (previewScore != null) {
                Text(
                    text = "Score: $previewScore%",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )

        Spacer(modifier = Modifier.height(12.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            prompts.forEachIndexed { idx, prompt ->
                SrhiPromptRow(
                    prompt = prompt,
                    selectedScore = answers[idx],
                    onSelect = { value -> answers[idx] = value },
                )
                if (idx < prompts.lastIndex) {
                    HorizontalDivider(color = HabitalThemeTokens.colors.border)
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                enabled = allAnswered,
                onClick = {
                    val values = answers.filterNotNull()
                    val normalized = SrhiScorer.score(values, instrument)
                    onSave(values, normalized)
                },
            ) {
                Text("Save check-in")
            }
        }
    }
}

@Composable
private fun SrhiPromptRow(
    prompt: SrhiPrompt,
    selectedScore: Int?,
    onSelect: (Int) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "${prompt.index}. ${prompt.text}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            LikertLabels.forEach { (value, label) ->
                val isSelected = selectedScore == value
                val containerColor = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                }
                val contentColor = if (isSelected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
                Surface(
                    onClick = { onSelect(value) },
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .semantics {
                            selected = isSelected
                            contentDescription = "Score $value, $label"
                        },
                    shape = RoundedCornerShape(10.dp),
                    color = containerColor,
                    border = if (isSelected) {
                        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                    } else {
                        BorderStroke(1.dp, HabitalThemeTokens.colors.border)
                    },
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = value.toString(),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = contentColor,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Strongly disagree",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "Strongly agree",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Preview(showBackground = true, name = "SRBAI Light")
@Composable
private fun SrhiCheckInSheetLightPreview() {
    HabitalTheme(themeMode = ThemeMode.LIGHT) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            SrhiCheckInContent(
                habitTitle = "Morning walk",
                instrument = SrhiInstrument.SRBAI_4,
                onDismiss = {},
                onSave = { _, _ -> },
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}

@Preview(showBackground = true, name = "SRBAI Dark")
@Composable
private fun SrhiCheckInSheetDarkPreview() {
    HabitalTheme(themeMode = ThemeMode.DARK) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            SrhiCheckInContent(
                habitTitle = "Read 20 pages",
                instrument = SrhiInstrument.SRBAI_4,
                onDismiss = {},
                onSave = { _, _ -> },
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}
