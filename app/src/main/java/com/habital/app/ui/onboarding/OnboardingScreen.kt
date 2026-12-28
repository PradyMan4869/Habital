package com.habital.app.ui.onboarding

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.Explore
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.habital.app.domain.campaign.RpgProgression
import com.habital.app.domain.model.AvatarClass
import com.habital.app.domain.model.ThemeMode
import com.habital.app.ui.theme.HabitalTheme
import com.habital.app.ui.theme.HabitalThemeTokens
import kotlin.math.roundToInt

@Composable
fun OnboardingScreen(
    campaignTitle: String,
    worldIntro: String,
    whyWeJourney: String,
    initialAvatarName: String = "Traveler",
    initialAvatarClass: AvatarClass = AvatarClass.SCOUT,
    onFinish: (avatarName: String, avatarClass: AvatarClass) -> Unit,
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
                    .widthIn(max = 600.dp)
                    .padding(horizontal = 20.dp, vertical = 16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Step ${page + 1} of 3",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (onSkip != null) {
                        TextButton(onClick = onSkip) {
                            Text("Skip")
                        }
                    }
                }

                // Page dots
                Row(
                    modifier = Modifier.padding(top = 4.dp, bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    repeat(3) { index ->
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
                        0 -> JourneyPage(
                            campaignTitle = campaignTitle,
                            worldIntro = worldIntro,
                            whyWeJourney = whyWeJourney,
                        )
                        1 -> TravelerPage(
                            avatarName = avatarName,
                            onAvatarNameChange = { avatarName = it },
                            selectedClass = avatarClass,
                            onClassSelected = { avatarClass = it },
                        )
                        else -> RulesPage()
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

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
                        onClick = {
                            if (page < 2) {
                                page++
                            } else {
                                val cleanedName = avatarName.trim().ifBlank { "Traveler" }
                                onFinish(cleanedName, avatarClass)
                            }
                        },
                        modifier = Modifier
                            .weight(if (page > 0) 1f else 2f)
                            .height(50.dp),
                    ) {
                        Text(if (page < 2) "Next" else "Start expedition")
                    }
                }
            }
        }
    }
}

@Composable
private fun JourneyPage(
    campaignTitle: String,
    worldIntro: String,
    whyWeJourney: String,
) {
    Surface(
        modifier = Modifier.size(56.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Rounded.Explore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp),
            )
        }
    }

    Text(
        text = campaignTitle.ifBlank { "The Journey Begins" },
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "The world",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = worldIntro.ifBlank {
                    "Winter storms close the high road every year. Small daily habits light the lanterns that keep the path open."
                },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Why you travel",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.secondary,
            )
            Text(
                text = whyWeJourney.ifBlank {
                    "Each finished habit deals damage to the boss ahead. You do not need perfect days. Steady effort clears the pass."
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
        text = "Pick a name and class. You can change them later in Settings.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    OutlinedTextField(
        value = avatarName,
        onValueChange = onAvatarNameChange,
        label = { Text("Avatar name") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )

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
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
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

    Text(
        text = "Gear unlocks as you log active days",
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onBackground,
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, HabitalThemeTokens.colors.border),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RpgProgression.equipmentCatalog.filter { it.requiredDays > 0 }.forEach { gear ->
                val bonusPct = (gear.damageBonus * 100.0).roundToInt()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Day ${gear.requiredDays} · ${gear.name}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Text(
                            text = "+$bonusPct%",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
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
private fun RulesPage() {
    Text(
        text = "How progress works",
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
    )
    Text(
        text = "Every check stays honest and offline. Only today can be logged.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    RuleInfoCard(
        icon = Icons.Rounded.Bolt,
        title = "Daily and interval habits",
        body = "Longer intervals deal more damage per tap. Missing a day lowers your next hit slightly, never to zero.",
    )
    RuleInfoCard(
        icon = Icons.Rounded.AutoAwesome,
        title = "Category bonuses",
        body = "Pick a category like Study or Exercise to earn a damage multiplier on every check-in.",
    )
    RuleInfoCard(
        icon = Icons.Rounded.TrackChanges,
        title = "Numeric targets",
        body = "Track numbers like steps or pages. Logging 6,000 of 8,000 steps deals 75% of full damage.",
    )
    RuleInfoCard(
        icon = Icons.Rounded.Shield,
        title = "Bad-habit clean streaks",
        body = "Tap Clean to build from 1 to 10 damage a day. Tap Slipped to reset the streak honestly.",
    )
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
            onFinish = { _, _ -> },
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
            onFinish = { _, _ -> },
        )
    }
}
