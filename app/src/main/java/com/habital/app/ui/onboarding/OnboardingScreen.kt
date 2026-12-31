package com.habital.app.ui.onboarding

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.habital.app.R
import com.habital.app.domain.model.AvatarClass
import com.habital.app.domain.model.ThemeMode
import com.habital.app.ui.hero.heroDrawableForClass
import com.habital.app.ui.theme.HabitalTheme
import com.habital.app.ui.theme.HabitalThemeTokens

private const val TOTAL_STEPS = 5

@Composable
fun OnboardingScreen(
    campaignTitle: String,
    worldIntro: String,
    whyWeJourney: String,
    enemyProfile: String = "",
    initialAvatarName: String = "Traveler",
    initialAvatarClass: AvatarClass = AvatarClass.SCOUT,
    onFinish: (avatarName: String, avatarClass: AvatarClass) -> Unit,
    onAddFirstHabit: ((avatarName: String, avatarClass: AvatarClass) -> Unit)? = null,
    onSkip: (() -> Unit)? = null,
) {
    var page by remember { mutableIntStateOf(0) }
    var avatarName by remember { mutableStateOf(initialAvatarName) }
    var avatarClass by remember { mutableStateOf(initialAvatarClass) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 620.dp)
                    .padding(horizontal = 20.dp, vertical = 16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Step ${page + 1} of $TOTAL_STEPS",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (onSkip != null) {
                        TextButton(onClick = onSkip) {
                            Text("Skip")
                        }
                    }
                }

                Row(
                    modifier = Modifier.padding(top = 4.dp, bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    repeat(TOTAL_STEPS) { index ->
                        Box(
                            modifier = Modifier
                                .height(6.dp)
                                .weight(1f)
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    if (index <= page) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                ),
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    when (page) {
                        0 -> WorldPage(
                            campaignTitle = campaignTitle,
                            worldIntro = worldIntro,
                        )
                        1 -> PurposePage(
                            whyWeJourney = whyWeJourney,
                            enemyProfile = enemyProfile,
                        )
                        2 -> TravelerPage(
                            avatarName = avatarName,
                            onAvatarNameChange = { avatarName = it },
                            selectedClass = avatarClass,
                            onClassSelected = { avatarClass = it },
                        )
                        3 -> RulesPage()
                        else -> ReadyPage(
                            avatarName = avatarName.trim().ifBlank { "Traveler" },
                            avatarClass = avatarClass,
                            campaignTitle = campaignTitle,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (page == TOTAL_STEPS - 1) {
                    val cleanedName = avatarName.trim().ifBlank { "Traveler" }
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { onFinish(cleanedName, avatarClass) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                        ) {
                            Text("Start expedition")
                        }
                        if (onAddFirstHabit != null) {
                            OutlinedButton(
                                onClick = { onAddFirstHabit(cleanedName, avatarClass) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                            ) {
                                Text("Add first habit")
                            }
                        }
                        TextButton(
                            onClick = { page-- },
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        ) {
                            Text("Back")
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (page > 0) {
                            OutlinedButton(
                                onClick = { page-- },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp),
                            ) {
                                Text("Back")
                            }
                        }
                        Button(
                            onClick = { page++ },
                            modifier = Modifier
                                .weight(if (page > 0) 1f else 2f)
                                .height(50.dp),
                        ) {
                            Text("Next")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WorldPage(
    campaignTitle: String,
    worldIntro: String,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp),
        shape = MaterialTheme.shapes.large,
        color = Color(0xFFF7F6F1),
        border = BorderStroke(1.dp, HabitalThemeTokens.colors.border),
    ) {
        Image(
            painter = painterResource(id = R.drawable.world_banner),
            contentDescription = "Expedition world banner",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }

    Text(
        text = campaignTitle.ifBlank { "The World Ahead" },
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, HabitalThemeTokens.colors.border),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "The world",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = worldIntro.ifBlank {
                    "Seven stone watchtowers once kept the coastal causeway lit from harbor to high pass. One winter the beacons went dark, one after another. Snow drifted over the arches, and villages stopped hearing from the ridge."
                },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Nobody sends an army to relight the road. The lanterns only burn for steady hands that keep moving day after day.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PurposePage(
    whyWeJourney: String,
    enemyProfile: String,
) {
    Text(
        text = "Why you set out",
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, HabitalThemeTokens.colors.border),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Your mission",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.secondary,
            )
            Text(
                text = whyWeJourney.ifBlank {
                    "You set out alone before December 20 with a single pack and a promise. Every finished habit relights a piece of the road and drives back the cold that sealed the causeway."
                },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "You do not need perfect days. A missed check slows your step slightly, and the next completed habit puts you right back on pace.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, HabitalThemeTokens.colors.border),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "What stands in the way",
                style = MaterialTheme.typography.titleSmall,
                color = HabitalThemeTokens.colors.boss,
            )
            Text(
                text = enemyProfile.ifBlank {
                    "A seasonal boss blocks the expedition road. Show up daily, rebuild after missed days, and wear its HP down before the year ends."
                },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun TravelerPage(
    avatarName: String,
    onAvatarNameChange: (String) -> Unit,
    selectedClass: AvatarClass,
    onClassSelected: (AvatarClass) -> Unit,
) {
    Text(
        text = "Your traveler",
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
    )
    Text(
        text = "Pick a name and class. Equipment unlocks are cosmetic, so every habit stays fair.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Surface(
            modifier = Modifier.size(92.dp),
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFFF7F6F1),
            border = BorderStroke(1.dp, HabitalThemeTokens.colors.border),
        ) {
            Image(
                painter = painterResource(id = heroDrawableForClass(selectedClass)),
                contentDescription = "${selectedClass.label} preview",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp),
            )
        }

        OutlinedTextField(
            value = avatarName,
            onValueChange = onAvatarNameChange,
            label = { Text("Avatar name") },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
    }

    Text(
        text = "Choose a class",
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onBackground,
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AvatarClass.entries.forEach { avatarClass ->
            val selected = avatarClass == selectedClass
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onClassSelected(avatarClass) },
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(
                    containerColor = if (selected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                ),
                border = BorderStroke(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        HabitalThemeTokens.colors.border
                    },
                ),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        modifier = Modifier.size(44.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFF7F6F1),
                    ) {
                        Image(
                            painter = painterResource(id = heroDrawableForClass(avatarClass)),
                            contentDescription = avatarClass.label,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize().padding(3.dp),
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = avatarClass.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (selected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                        Text(
                            text = avatarClass.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (selected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RulesPage() {
    Text(
        text = "How habits work",
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
    )
    Text(
        text = "Every check stays honest and offline. Only today can be logged.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    RuleInfoCard(
        icon = Icons.Rounded.CheckCircle,
        title = "Yes / No habits",
        body = "Tap once to complete today and deal damage to the active boss.",
    )
    RuleInfoCard(
        icon = Icons.Rounded.TrackChanges,
        title = "Numeric targets",
        body = "Track steps, pages, or minutes. Logging 6,000 of 8,000 steps deals 75% damage.",
    )
    RuleInfoCard(
        icon = Icons.Rounded.Shield,
        title = "Bad-habit clean streaks",
        body = "Tap Clean to grow from 1 to 10 damage a day. Tap Slipped to reset the streak to 0.",
    )
    RuleInfoCard(
        icon = Icons.Rounded.CalendarToday,
        title = "Flexible intervals",
        body = "Use daily, every N days, monthly dates, or weekly and monthly quotas.",
    )
    RuleInfoCard(
        icon = Icons.Rounded.AutoAwesome,
        title = "Categories",
        body = "Tag habits like Study or Exercise to earn a clear damage multiplier.",
    )
    RuleInfoCard(
        icon = Icons.Rounded.Favorite,
        title = "Soft miss recovery",
        body = "Missing a day lowers your next hit slightly. It never drops to zero or wipes your progress.",
    )
}

@Composable
private fun ReadyPage(
    avatarName: String,
    avatarClass: AvatarClass,
    campaignTitle: String,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Surface(
            modifier = Modifier.size(116.dp),
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFFF7F6F1),
            border = BorderStroke(1.dp, HabitalThemeTokens.colors.border),
        ) {
            Image(
                painter = painterResource(id = heroDrawableForClass(avatarClass)),
                contentDescription = avatarName,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(8.dp),
            )
        }

        Text(
            text = "Ready for Day 1",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, HabitalThemeTokens.colors.border),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Traveler", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("$avatarName · ${avatarClass.label}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Campaign", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(campaignTitle.ifBlank { "Active Expedition" }, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Privacy", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("100% offline", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        Text(
            text = "Start with one or two simple habits. You can replay this guide anytime in Settings.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun RuleInfoCard(
    icon: ImageVector,
    title: String,
    body: String,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, HabitalThemeTokens.colors.border),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Preview(showBackground = true, name = "Onboarding Light")
@Composable
private fun OnboardingLightPreview() {
    HabitalTheme(themeMode = ThemeMode.LIGHT) {
        OnboardingScreen(
            campaignTitle = "The Frostgate Watch",
            worldIntro = "The pass above Frostgate freezes hard each December. A lone warden blocks the high road.",
            whyWeJourney = "Light the watch fires with small daily habits. Each check pushes the frost back.",
            enemyProfile = "An ancient ice sentry guarding the gate.",
            onFinish = { _, _ -> },
            onAddFirstHabit = { _, _ -> },
            onSkip = {},
        )
    }
}

@Preview(showBackground = true, name = "Onboarding Dark")
@Composable
private fun OnboardingDarkPreview() {
    HabitalTheme(themeMode = ThemeMode.DARK) {
        OnboardingScreen(
            campaignTitle = "The Frostgate Watch",
            worldIntro = "The pass above Frostgate freezes hard each December. A lone warden blocks the high road.",
            whyWeJourney = "Light the watch fires with small daily habits. Each check pushes the frost back.",
            enemyProfile = "An ancient ice sentry guarding the gate.",
            onFinish = { _, _ -> },
        )
    }
}
