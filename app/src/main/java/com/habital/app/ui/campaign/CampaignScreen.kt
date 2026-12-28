package com.habital.app.ui.campaign

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.habital.app.domain.model.ThemeMode
import com.habital.app.ui.theme.HabitalTheme
import com.habital.app.ui.theme.HabitalThemeTokens

data class ChapterTimelineItemUi(
    val index: Int,
    val title: String,
    val thresholdPercent: Int,
    val loreText: String,
    val isUnlocked: Boolean,
    val isCurrent: Boolean,
)

data class MasteryQueueItemUi(
    val habitId: String,
    val habitTitle: String,
    val reasonText: String,
)

data class CampaignUiState(
    val campaignId: String = "",
    val title: String = "",
    val isPrologue: Boolean = false,
    val bossName: String = "",
    val bossArchetype: String = "",
    val bossLore: String = "",
    val hpRemaining: Int = 0,
    val hpMax: Int = 0,
    val damageDealt: Int = 0,
    val isCompleted: Boolean = false,
    val daysRemaining: Long = 0,
    val endDateLabel: String = "",
    val chapters: List<ChapterTimelineItemUi> = emptyList(),
    val masteryQueue: List<MasteryQueueItemUi> = emptyList(),
    val isLoading: Boolean = false,
)

@Composable
fun CampaignScreen(
    uiState: CampaignUiState,
    onOpenMasteryCheck: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        val isExpanded = maxWidth >= 840.dp
        val isMedium = maxWidth >= 600.dp && !isExpanded

        if (isExpanded) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item(key = "boss_card") {
                        BossCard(uiState = uiState)
                    }

                    if (uiState.masteryQueue.isNotEmpty()) {
                        item(key = "mastery_header") {
                            MasteryHeader()
                        }

                        items(uiState.masteryQueue, key = { "mc_${it.habitId}" }) { item ->
                            MasteryCheckCard(
                                item = item,
                                onStart = { onOpenMasteryCheck(item.habitId) },
                            )
                        }
                    }

                    if (!uiState.isLoading && uiState.bossName.isBlank()) {
                        item(key = "empty_campaign") {
                            CampaignEmptyCard()
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (uiState.chapters.isNotEmpty()) {
                        item(key = "chapters_header") {
                            Text(
                                text = "Expedition Chapters",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        }

                        items(uiState.chapters, key = { "ch_${it.index}" }) { chapter ->
                            ChapterTimelineCard(chapter = chapter)
                        }
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter,
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxHeight()
                        .then(if (isMedium) Modifier.widthIn(max = 760.dp) else Modifier)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item(key = "boss_card") {
                        BossCard(uiState = uiState)
                    }

                    if (uiState.masteryQueue.isNotEmpty()) {
                        item(key = "mastery_header") {
                            MasteryHeader()
                        }

                        items(uiState.masteryQueue, key = { "mc_${it.habitId}" }) { item ->
                            MasteryCheckCard(
                                item = item,
                                onStart = { onOpenMasteryCheck(item.habitId) },
                            )
                        }
                    }

                    if (uiState.chapters.isNotEmpty()) {
                        item(key = "chapters_header") {
                            Text(
                                text = "Expedition Chapters",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        }

                        items(uiState.chapters, key = { "ch_${it.index}" }) { chapter ->
                            ChapterTimelineCard(chapter = chapter)
                        }
                    }

                    if (!uiState.isLoading && uiState.bossName.isBlank()) {
                        item(key = "empty_campaign") {
                            CampaignEmptyCard()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MasteryHeader() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Psychology,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = "Mastery Check",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}

@Composable
internal fun BossCard(uiState: CampaignUiState) {
    val extended = HabitalThemeTokens.colors
    val hpProgress = if (uiState.hpMax > 0) {
        (uiState.hpRemaining.toFloat() / uiState.hpMax.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val defeatedPercent = if (uiState.hpMax > 0) {
        (((uiState.hpMax - uiState.hpRemaining).toFloat() / uiState.hpMax.toFloat()) * 100f)
            .toInt()
            .coerceIn(0, 100)
    } else {
        0
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, extended.border),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (uiState.isPrologue) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                ) {
                    Text(
                        text = if (uiState.isPrologue) "Winter Prologue" else "Annual Expedition",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (uiState.isPrologue) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarToday,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = countdownLabel(uiState.daysRemaining, uiState.endDateLabel),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                BossSpriteView(
                    campaignId = uiState.campaignId,
                    damageDealtTotal = uiState.damageDealt,
                    accentColor = if (uiState.isPrologue) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.secondary
                    },
                    isDefeated = uiState.isCompleted,
                    size = 96.dp,
                )

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = uiState.bossName.ifBlank { "Campaign Boss" },
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = uiState.title,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (uiState.isCompleted) "Boss defeated" else "${uiState.hpRemaining} HP left",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (uiState.isCompleted) MaterialTheme.colorScheme.primary else extended.boss,
                    )
                    Text(
                        text = "$defeatedPercent% dealt",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                LinearProgressIndicator(
                    progress = { hpProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(6.dp)),
                    color = if (uiState.isCompleted) MaterialTheme.colorScheme.primary else extended.boss,
                    trackColor = extended.bossContainer,
                    strokeCap = StrokeCap.Round,
                )

                Text(
                    text = "${uiState.damageDealt} total damage dealt of ${uiState.hpMax} HP",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (uiState.bossLore.isNotBlank()) {
                Text(
                    text = uiState.bossLore,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun MasteryCheckCard(
    item: MasteryQueueItemUi,
    onStart: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, HabitalThemeTokens.colors.border),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = item.habitTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = item.reasonText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Button(
                onClick = onStart,
                modifier = Modifier.height(40.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
            ) {
                Text(text = "Check")
            }
        }
    }
}

@Composable
private fun ChapterTimelineCard(chapter: ChapterTimelineItemUi) {
    val extended = HabitalThemeTokens.colors
    val borderColor = when {
        chapter.isCurrent -> MaterialTheme.colorScheme.secondary
        chapter.isUnlocked -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
        else -> extended.border
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (chapter.isUnlocked) {
                MaterialTheme.colorScheme.surface
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
        ),
        border = BorderStroke(1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            chapter.isUnlocked -> MaterialTheme.colorScheme.primaryContainer
                            chapter.isCurrent -> MaterialTheme.colorScheme.secondaryContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (chapter.isUnlocked) {
                        Icons.Rounded.CheckCircle
                    } else {
                        Icons.Rounded.Lock
                    },
                    contentDescription = null,
                    tint = if (chapter.isUnlocked) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(18.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = chapter.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${chapter.thresholdPercent}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Text(
                    text = if (chapter.isUnlocked) {
                        chapter.loreText
                    } else {
                        "Deal ${chapter.thresholdPercent}% damage to unlock this chapter."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CampaignEmptyCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, HabitalThemeTokens.colors.border),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Campaign loading",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Your expedition pack will appear here once ready.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun countdownLabel(daysRemaining: Long, endDateLabel: String): String {
    return when {
        daysRemaining <= 0L -> "Ends $endDateLabel"
        daysRemaining == 1L -> "1 day left ($endDateLabel)"
        else -> "$daysRemaining days left ($endDateLabel)"
    }
}

private val previewCampaignState = CampaignUiState(
    campaignId = "winter_prologue_2026",
    title = "The Frostgate Watch",
    isPrologue = true,
    bossName = "Rime Warden",
    bossArchetype = "Winter Sentinel",
    bossLore = "Cold winds hit the outer gate. Hold steady through December and clear the pass before the new year.",
    hpRemaining = 210,
    hpMax = 340,
    damageDealt = 130,
    isCompleted = false,
    daysRemaining = 4,
    endDateLabel = "Dec 31",
    masteryQueue = listOf(
        MasteryQueueItemUi(
            habitId = "h1",
            habitTitle = "Morning walk",
            reasonText = "4 quick items. Takes under a minute.",
        ),
    ),
    chapters = listOf(
        ChapterTimelineItemUi(
            index = 1,
            title = "Ch. 1 · The Frozen Gate",
            thresholdPercent = 0,
            loreText = "You light the first watch fire above the valley.",
            isUnlocked = true,
            isCurrent = false,
        ),
        ChapterTimelineItemUi(
            index = 2,
            title = "Ch. 2 · Cracks in the Ice",
            thresholdPercent = 35,
            loreText = "The outer frost wall splits. Keep moving each day.",
            isUnlocked = true,
            isCurrent = true,
        ),
        ChapterTimelineItemUi(
            index = 3,
            title = "Ch. 3 · Clear Pass",
            thresholdPercent = 100,
            loreText = "The pass opens toward Ashpeak for the new year.",
            isUnlocked = false,
            isCurrent = false,
        ),
    ),
)

@Preview(showBackground = true, name = "Campaign Light")
@Composable
private fun CampaignScreenLightPreview() {
    HabitalTheme(themeMode = ThemeMode.LIGHT) {
        CampaignScreen(
            uiState = previewCampaignState,
            onOpenMasteryCheck = {},
        )
    }
}

@Preview(showBackground = true, name = "Campaign Dark")
@Composable
private fun CampaignScreenDarkPreview() {
    HabitalTheme(themeMode = ThemeMode.DARK) {
        CampaignScreen(
            uiState = previewCampaignState,
            onOpenMasteryCheck = {},
        )
    }
}

@Preview(showBackground = true, widthDp = 960, heightDp = 640, name = "Campaign Tablet")
@Composable
private fun CampaignScreenTabletPreview() {
    HabitalTheme(themeMode = ThemeMode.LIGHT) {
        CampaignScreen(
            uiState = previewCampaignState,
            onOpenMasteryCheck = {},
        )
    }
}
