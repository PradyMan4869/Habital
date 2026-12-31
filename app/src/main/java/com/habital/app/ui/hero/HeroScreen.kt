package com.habital.app.ui.hero

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.habital.app.R
import com.habital.app.domain.model.AvatarClass
import com.habital.app.domain.model.BattleEventType
import com.habital.app.domain.model.CosmeticGear
import com.habital.app.domain.model.EquipmentSet
import com.habital.app.domain.model.EquipmentSlot
import com.habital.app.domain.model.HeroHealthState
import com.habital.app.domain.model.ThemeMode
import com.habital.app.ui.theme.HabitalTheme
import com.habital.app.ui.theme.HabitalThemeTokens

@DrawableRes
internal fun heroDrawableForClass(avatarClass: AvatarClass): Int = when (avatarClass) {
    AvatarClass.WARDEN -> R.drawable.hero_knight
    AvatarClass.SCHOLAR -> R.drawable.hero_scholar
    AvatarClass.SCOUT -> R.drawable.hero_mage
}

@Composable
fun HeroScreen(
    uiState: HeroUiState,
    onSelectSetFilter: (EquipmentSet?) -> Unit,
    onEquipGear: (CosmeticGear) -> Unit,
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
                        .weight(0.95f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item(key = "hero_card") {
                        HeroProfileCard(uiState = uiState)
                    }
                    item(key = "cosmetic_note") {
                        CosmeticFairnessNote()
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1.05f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "wardrobe_header") {
                        WardrobeHeader(
                            selectedSet = uiState.selectedSetFilter,
                            onSelectSet = onSelectSetFilter,
                        )
                    }
                    items(uiState.wardrobeItems, key = { it.gear.id }) { item ->
                        GearWardrobeCard(
                            item = item,
                            bestStreakDays = uiState.bestStreakDays,
                            onEquip = { onEquipGear(item.gear) },
                        )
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
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item(key = "hero_card") {
                        HeroProfileCard(uiState = uiState)
                    }
                    item(key = "cosmetic_note") {
                        CosmeticFairnessNote()
                    }
                    item(key = "wardrobe_header") {
                        WardrobeHeader(
                            selectedSet = uiState.selectedSetFilter,
                            onSelectSet = onSelectSetFilter,
                        )
                    }
                    items(uiState.wardrobeItems, key = { it.gear.id }) { item ->
                        GearWardrobeCard(
                            item = item,
                            bestStreakDays = uiState.bestStreakDays,
                            onEquip = { onEquipGear(item.gear) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroProfileCard(uiState: HeroUiState) {
    val extended = HabitalThemeTokens.colors
    val equippedKey = "${uiState.equippedWeapon?.id}_${uiState.equippedArmor?.id}_${uiState.equippedRelic?.id}"
    val avatarScale = remember { Animatable(1f) }
    LaunchedEffect(equippedKey) {
        avatarScale.snapTo(0.92f)
        avatarScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
    }
    val hpProgress = if (uiState.heroHealth.maxHp > 0) {
        (uiState.heroHealth.currentHp.toFloat() / uiState.heroHealth.maxHp.toFloat()).coerceIn(0f, 1f)
    } else {
        1f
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Surface(
                    modifier = Modifier
                        .size(96.dp)
                        .scale(avatarScale.value),
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFFF7F6F1),
                    border = BorderStroke(1.dp, extended.border),
                ) {
                    Image(
                        painter = painterResource(id = heroDrawableForClass(uiState.avatarClass)),
                        contentDescription = "${uiState.avatarName} avatar",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(6.dp),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = uiState.avatarName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = uiState.avatarClass.label,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Best streak: ${uiState.bestStreakDays}d",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "${uiState.distinctActiveDays} active days",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (uiState.trophies.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.EmojiEvents,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = "${uiState.trophies.size} ${if (uiState.trophies.size == 1) "trophy" else "trophies"}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                        }
                    }
                }
            }

            // Hero HP bar
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Hero HP",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Text(
                        text = "${uiState.heroHealth.currentHp} / ${uiState.heroHealth.maxHp}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                LinearProgressIndicator(
                    progress = { hpProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(6.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.primaryContainer,
                    strokeCap = StrokeCap.Round,
                )
            }

            // 3 Equipped slots
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                EquippedSlotChip(
                    slotLabel = "Weapon",
                    gear = uiState.equippedWeapon,
                    modifier = Modifier.weight(1f),
                )
                EquippedSlotChip(
                    slotLabel = "Armor",
                    gear = uiState.equippedArmor,
                    modifier = Modifier.weight(1f),
                )
                EquippedSlotChip(
                    slotLabel = "Relic",
                    gear = uiState.equippedRelic,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun EquippedSlotChip(
    slotLabel: String,
    gear: CosmeticGear?,
    modifier: Modifier = Modifier,
) {
    val extended = HabitalThemeTokens.colors
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, extended.border),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Surface(
                modifier = Modifier.size(44.dp),
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFF7F6F1),
                border = BorderStroke(1.dp, extended.border),
            ) {
                Image(
                    painter = painterResource(
                        id = gear?.let { GearIconCatalog.drawableFor(it.spriteKey) }
                            ?: R.drawable.habital_emblem,
                    ),
                    contentDescription = gear?.name ?: slotLabel,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp),
                )
            }
            Text(
                text = slotLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = gear?.name ?: "None",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CosmeticFairnessNote() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer,
        border = BorderStroke(1.dp, HabitalThemeTokens.colors.border),
    ) {
        Text(
            text = "Equipment is cosmetic. All habits keep fair, equal base damage.",
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
}

@Composable
private fun WardrobeHeader(
    selectedSet: EquipmentSet?,
    onSelectSet: (EquipmentSet?) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Wardrobe",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                FilterChip(
                    selected = selectedSet == null,
                    onClick = { onSelectSet(null) },
                    label = { Text("All") },
                )
            }
            items(EquipmentSet.entries) { set ->
                val label = set.name.lowercase().replaceFirstChar { it.uppercase() }
                FilterChip(
                    selected = selectedSet == set,
                    onClick = { onSelectSet(set) },
                    label = { Text(label) },
                )
            }
        }
    }
}

@Composable
private fun GearWardrobeCard(
    item: HeroGearItemUi,
    bestStreakDays: Int,
    onEquip: () -> Unit,
) {
    val extended = HabitalThemeTokens.colors
    val gear = item.gear
    val slotLabel = gear.slot.name.lowercase().replaceFirstChar { it.uppercase() }
    val setLabel = gear.set.name.lowercase().replaceFirstChar { it.uppercase() }
    val progress = if (gear.requiredStreakDays > 0) {
        (bestStreakDays.toFloat() / gear.requiredStreakDays.toFloat()).coerceIn(0f, 1f)
    } else {
        1f
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (item.isUnlocked) {
                MaterialTheme.colorScheme.surface
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
        ),
        border = BorderStroke(
            width = if (item.isEquipped) 2.dp else 1.dp,
            color = if (item.isEquipped) MaterialTheme.colorScheme.primary else extended.border,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                modifier = Modifier.size(54.dp),
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFFF7F6F1),
                border = BorderStroke(1.dp, extended.border),
            ) {
                Image(
                    painter = painterResource(id = GearIconCatalog.drawableFor(gear.spriteKey)),
                    contentDescription = gear.name,
                    contentScale = ContentScale.Fit,
                    alpha = if (item.isUnlocked) 1f else 0.45f,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(5.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = gear.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "$setLabel · $slotLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = gear.lore,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (!item.isUnlocked && gear.requiredStreakDays > 0) {
                    Spacer(modifier = Modifier.height(2.dp))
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
                    Text(
                        text = "$bestStreakDays / ${gear.requiredStreakDays} day streak",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (item.isEquipped) {
                OutlinedButton(
                    onClick = {},
                    enabled = false,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier.height(36.dp),
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Equipped", style = MaterialTheme.typography.labelSmall)
                }
            } else if (item.isUnlocked) {
                Button(
                    onClick = onEquip,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier.height(36.dp),
                ) {
                    Text("Equip", style = MaterialTheme.typography.labelSmall)
                }
            } else {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = "Locked",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

private val previewHeroState = HeroUiState(
    avatarName = "Rowan",
    avatarClass = AvatarClass.WARDEN,
    heroHealth = HeroHealthState(84, 100, BattleEventType.PLAYER_ATTACK, 10),
    bestStreakDays = 14,
    distinctActiveDays = 22,
    equippedWeapon = CosmeticGear("iron_blade", "Iron Blade", EquipmentSlot.WEAPON, EquipmentSet.KNIGHT, 3, "Forged for steady hands.", "iron_blade"),
    equippedArmor = CosmeticGear("traveler_tunic", "Traveler Tunic", EquipmentSlot.ARMOR, EquipmentSet.STARTER, 0, "Light cloth for long roads.", "traveler_tunic"),
    equippedRelic = CosmeticGear("brass_lantern", "Brass Lantern", EquipmentSlot.RELIC, EquipmentSet.STARTER, 0, "A warm flame on dark paths.", "brass_lantern"),
    wardrobeItems = listOf(
        HeroGearItemUi(
            gear = CosmeticGear("iron_blade", "Iron Blade", EquipmentSlot.WEAPON, EquipmentSet.KNIGHT, 3, "Forged for steady hands.", "iron_blade"),
            isUnlocked = true,
            isEquipped = true,
        ),
        HeroGearItemUi(
            gear = CosmeticGear("shielded_mail", "Shielded Mail", EquipmentSlot.ARMOR, EquipmentSet.KNIGHT, 14, "Links that hold firm.", "shielded_mail"),
            isUnlocked = true,
            isEquipped = false,
        ),
        HeroGearItemUi(
            gear = CosmeticGear("crest_resolve", "Crest of Resolve", EquipmentSlot.RELIC, EquipmentSet.KNIGHT, 30, "Worn by those who stay the course.", "crest_resolve"),
            isUnlocked = false,
            isEquipped = false,
        ),
    ),
)

@Preview(showBackground = true, name = "Hero Light")
@Composable
private fun HeroScreenLightPreview() {
    HabitalTheme(themeMode = ThemeMode.LIGHT) {
        HeroScreen(
            uiState = previewHeroState,
            onSelectSetFilter = {},
            onEquipGear = {},
        )
    }
}

@Preview(showBackground = true, name = "Hero Dark")
@Composable
private fun HeroScreenDarkPreview() {
    HabitalTheme(themeMode = ThemeMode.DARK) {
        HeroScreen(
            uiState = previewHeroState,
            onSelectSetFilter = {},
            onEquipGear = {},
        )
    }
}
