package com.habital.app.ui.campaign

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Person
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.habital.app.domain.model.AchievementItem
import com.habital.app.domain.model.AvatarClass
import com.habital.app.domain.model.BattleEventType
import com.habital.app.domain.model.BossTrophy
import com.habital.app.domain.model.ThemeMode
import java.time.format.DateTimeFormatter
import java.util.Locale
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

data class EquipmentProgressUi(
    val id: String,
    val name: String,
    val slot: String,
    val description: String,
    val requiredDays: Int,
    val damageBonusPercent: Int,
    val isUnlocked: Boolean,
)

data class CampaignUiState(
    val campaignId: String = "",
    val title: String = "",
    val isPrologue: Boolean = false,
    val bossName: String = "",
    val bossArchetype: String = "",
    val bossLore: String = "",
    val worldIntro: String = "",
    val whyWeJourney: String = "",
    val enemyProfile: String = "",
    val hpRemaining: Int = 0,
    val hpMax: Int = 0,
    val damageDealt: Int = 0,
    val isCompleted: Boolean = false,
    val daysRemaining: Long = 0,
    val endDateLabel: String = "",
    val avatarName: String = "Traveler",
    val avatarClass: AvatarClass = AvatarClass.SCOUT,
    val avatarClassLabel: String = "Scout",
    val heroHp: Int = 100,
    val heroMaxHp: Int = 100,
    val battleEventType: BattleEventType = BattleEventType.NONE,
    val distinctActiveDays: Int = 0,
    val equipmentBonusPercent: Int = 0,
    val equipment: List<EquipmentProgressUi> = emptyList(),
    val trophies: List<BossTrophy> = emptyList(),
    val achievements: List<AchievementItem> = emptyList(),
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
                    if (uiState.isCompleted) {
                        val activeTrophy = uiState.trophies.firstOrNull { it.campaignId == uiState.campaignId }
                        item(key = "active_trophy_card") {
                            BossDefeatedTrophyCard(
                                bossName = uiState.bossName,
                                campaignTitle = uiState.title,
                                defeatedDateLabel = activeTrophy?.defeatedDate
                                    ?.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault()))
                                    ?: uiState.endDateLabel,
                                damageDealt = uiState.damageDealt,
                            )
                        }
                    }
                    if (uiState.trophies.isNotEmpty()) {
                        item(key = "hall_of_trophies") {
                            HallOfTrophiesSection(trophies = uiState.trophies)
                        }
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
                    item(key = "traveler_card") {
                        TravelerEquipmentCard(uiState = uiState)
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
                    if (uiState.worldIntro.isNotBlank() || uiState.whyWeJourney.isNotBlank() || uiState.enemyProfile.isNotBlank()) {
                        item(key = "dossier_card") {
                            StoryDossierCard(uiState = uiState)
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
                    if (uiState.achievements.isNotEmpty()) {
                        item(key = "achievements_section") {
                            AchievementsSection(achievements = uiState.achievements)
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
                    if (uiState.isCompleted) {
                        val activeTrophy = uiState.trophies.firstOrNull { it.campaignId == uiState.campaignId }
                        item(key = "active_trophy_card") {
                            BossDefeatedTrophyCard(
                                bossName = uiState.bossName,
                                campaignTitle = uiState.title,
                                defeatedDateLabel = activeTrophy?.defeatedDate
                                    ?.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault()))
                                    ?: uiState.endDateLabel,
                                damageDealt = uiState.damageDealt,
                            )
                        }
                    }
                    if (uiState.trophies.isNotEmpty()) {
                        item(key = "hall_of_trophies") {
                            HallOfTrophiesSection(trophies = uiState.trophies)
                        }
                    }
                    item(key = "traveler_card") {
                        TravelerEquipmentCard(uiState = uiState)
                    }
                    if (uiState.worldIntro.isNotBlank() || uiState.whyWeJourney.isNotBlank() || uiState.enemyProfile.isNotBlank()) {
                        item(key = "dossier_card") {
                            StoryDossierCard(uiState = uiState)
                        }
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
                    if (uiState.achievements.isNotEmpty()) {
                        item(key = "achievements_section") {
                            AchievementsSection(achievements = uiState.achievements)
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
    val targetHpProgress = if (uiState.hpMax > 0) {
        (uiState.hpRemaining.toFloat() / uiState.hpMax.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val hpProgress by animateFloatAsState(
        targetValue = targetHpProgress,
        animationSpec = tween(420, easing = FastOutSlowInEasing),
        label = "campaignBossHp",
    )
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

            BattleStageView(
                campaignId = uiState.campaignId,
                avatarName = uiState.avatarName,
                avatarClass = uiState.avatarClass,
                heroHp = uiState.heroHp,
                heroMaxHp = uiState.heroMaxHp,
                bossName = uiState.bossName.ifBlank { "Campaign Boss" },
                bossHpRemaining = uiState.hpRemaining,
                bossHpMax = uiState.hpMax,
                damageDealtTotal = uiState.damageDealt,
                battleEventType = uiState.battleEventType,
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    modifier = Modifier.size(40.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = extended.bossContainer,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (uiState.isCompleted) {
                                Icons.Rounded.AutoAwesome
                            } else {
                                Icons.Rounded.Shield
                            },
                            contentDescription = null,
                            tint = extended.boss,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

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
private fun TravelerEquipmentCard(uiState: CampaignUiState) {
    val extended = HabitalThemeTokens.colors
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, extended.border),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        modifier = Modifier.size(40.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    Column {
                        Text(
                            text = uiState.avatarName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${uiState.avatarClassLabel} · ${uiState.distinctActiveDays} active days",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Text(
                        text = "+${uiState.equipmentBonusPercent}% dmg",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }

            if (uiState.equipment.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    uiState.equipment.forEach { gear ->
                        val progress = if (gear.requiredDays > 0) {
                            (uiState.distinctActiveDays.toFloat() / gear.requiredDays.toFloat()).coerceIn(0f, 1f)
                        } else {
                            1f
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = gear.name,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontWeight = if (gear.isUnlocked) FontWeight.SemiBold else FontWeight.Normal,
                                    ),
                                    color = if (gear.isUnlocked) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                                Text(
                                    text = if (gear.isUnlocked) {
                                        if (gear.damageBonusPercent > 0) "+${gear.damageBonusPercent}%" else "Equipped"
                                    } else {
                                        "${uiState.distinctActiveDays} / ${gear.requiredDays} days"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (gear.isUnlocked) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                            if (!gear.isUnlocked && gear.requiredDays > 0) {
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = MaterialTheme.colorScheme.secondary,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                    strokeCap = StrokeCap.Round,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StoryDossierCard(uiState: CampaignUiState) {
    val extended = HabitalThemeTokens.colors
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MenuBook,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "Story & Enemy Dossier",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            if (uiState.worldIntro.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "The world",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = uiState.worldIntro,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            if (uiState.whyWeJourney.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Why you travel",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    Text(
                        text = uiState.whyWeJourney,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            if (uiState.enemyProfile.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Enemy profile",
                        style = MaterialTheme.typography.labelMedium,
                        color = extended.boss,
                    )
                    Text(
                        text = uiState.enemyProfile,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun BossDefeatedTrophyCard(
    bossName: String,
    campaignTitle: String,
    defeatedDateLabel: String,
    damageDealt: Int,
) {
    val infinite = rememberInfiniteTransition(label = "trophyPulse")
    val emblemScale by infinite.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "trophyScale",
    )
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                modifier = Modifier
                    .size(48.dp)
                    .scale(emblemScale),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondary,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondary,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = "Trophy Earned",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.secondary,
                )
                Text(
                    text = "$bossName defeated",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                    text = "$campaignTitle · $defeatedDateLabel · $damageDealt dmg",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
    }
}

@Composable
private fun HallOfTrophiesSection(trophies: List<BossTrophy>) {
    val dateFmt = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.EmojiEvents,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "Hall of Trophies",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            Text(
                text = "${trophies.size}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        trophies.forEach { trophy ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(22.dp),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = trophy.bossName,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${trophy.campaignTitle} · Defeated ${trophy.defeatedDate.format(dateFmt)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Text(
                            text = "${trophy.damageDealt} dmg",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AchievementsSection(achievements: List<AchievementItem>) {
    val unlockedCount = achievements.count { it.isUnlocked }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.EmojiEvents,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "Achievements",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            Text(
                text = "$unlockedCount / ${achievements.size}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        achievements.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rowItems.forEach { achievement ->
                    AchievementCard(
                        item = achievement,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (rowItems.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun AchievementCard(
    item: AchievementItem,
    modifier: Modifier = Modifier,
) {
    val extended = HabitalThemeTokens.colors
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (item.isUnlocked) {
                MaterialTheme.colorScheme.surface
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
        ),
        border = BorderStroke(
            1.dp,
            if (item.isUnlocked) MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f) else extended.border,
        ),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (item.isUnlocked) Icons.Rounded.CheckCircle else Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = if (item.isUnlocked) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = item.progressText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = item.title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = item.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MasteryCheckCard(
    item: MasteryQueueItemUi,
    onStart: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(),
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
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(),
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
    worldIntro = "The northern pass freezes every winter. Travellers rely on small watch fires to cross safely.",
    whyWeJourney = "Build steady habits before the new year. Each completed habit pushes the frost back.",
    enemyProfile = "An ancient ice sentry guarding the gate. Steady daily effort weakens its shield.",
    hpRemaining = 210,
    hpMax = 340,
    damageDealt = 130,
    isCompleted = false,
    daysRemaining = 4,
    endDateLabel = "Dec 31",
    avatarName = "Rowan",
    avatarClassLabel = "Scout",
    distinctActiveDays = 12,
    equipmentBonusPercent = 5,
    equipment = listOf(
        EquipmentProgressUi("lantern", "Lantern of First Steps", "Hand", "Starter light.", 0, 0, true),
        EquipmentProgressUi("boots", "Scout's Boots", "Feet", "Steady pace.", 7, 5, true),
        EquipmentProgressUi("journal", "Ironbound Journal", "Pack", "Recorded path.", 21, 8, false),
    ),
    achievements = listOf(
        AchievementItem("a1", "First Step", "Finish 1 habit check-in.", true, "1/1"),
        AchievementItem("a2", "Week Walker", "Log habits on 7 days.", true, "7/7"),
        AchievementItem("a3", "Iron Will", "Reach 21 active days.", false, "12/21"),
    ),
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
