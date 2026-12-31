package com.habital.app.ui.campaign

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.habital.app.R
import com.habital.app.domain.model.AvatarClass
import com.habital.app.domain.model.BattleEventType
import com.habital.app.ui.hero.heroDrawableForClass
import com.habital.app.ui.theme.HabitalThemeTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@DrawableRes
internal fun bossDrawableForCampaign(campaignId: String): Int {
    return if (campaignId.contains("prologue", ignoreCase = true) || campaignId.contains("winter", ignoreCase = true)) {
        R.drawable.boss_winter_prologue
    } else {
        R.drawable.boss_expedition_2027
    }
}

@Composable
fun BattleStageView(
    campaignId: String,
    avatarName: String,
    avatarClass: AvatarClass,
    heroHp: Int,
    heroMaxHp: Int,
    bossName: String,
    bossHpRemaining: Int,
    bossHpMax: Int,
    damageDealtTotal: Int,
    battleEventType: BattleEventType,
    modifier: Modifier = Modifier,
) {
    val extended = HabitalThemeTokens.colors

    // Idle breathing bob
    val infinite = rememberInfiniteTransition(label = "battleIdle")
    val heroBob by infinite.animateFloat(
        initialValue = 0f,
        targetValue = -5f,
        animationSpec = infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "heroBob",
    )
    val bossBob by infinite.animateFloat(
        initialValue = 0f,
        targetValue = -6f,
        animationSpec = infiniteRepeatable(tween(1750, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "bossBob",
    )
    val particlePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(6500, easing = LinearEasing), RepeatMode.Restart),
        label = "particlePhase",
    )

    // Combat animations
    val heroLunge = remember { Animatable(0f) }
    val bossLunge = remember { Animatable(0f) }
    val heroShake = remember { Animatable(0f) }
    val bossShake = remember { Animatable(0f) }
    val slashProgress = remember { Animatable(0f) }
    val bossHitFlash = remember { Animatable(0f) }
    val heroHitFlash = remember { Animatable(0f) }

    var floatingBossText by remember { mutableStateOf<String?>(null) }
    var floatingHeroText by remember { mutableStateOf<String?>(null) }
    var floatingHeroIsHeal by remember { mutableStateOf(true) }
    val floatOffsetBoss = remember { Animatable(0f) }
    val floatOffsetHero = remember { Animatable(0f) }

    var prevDamage by remember(campaignId) { mutableIntStateOf(damageDealtTotal) }
    var prevHeroHp by remember(campaignId) { mutableIntStateOf(heroHp) }

    // Player attack when boss damage increases
    LaunchedEffect(damageDealtTotal, heroHp) {
        val dmgDelta = damageDealtTotal - prevDamage
        val hpDelta = heroHp - prevHeroHp
        prevDamage = damageDealtTotal
        prevHeroHp = heroHp

        if (dmgDelta > 0) {
            floatingBossText = "-$dmgDelta DMG"
            if (hpDelta > 0) {
                floatingHeroText = "+$hpDelta HP"
                floatingHeroIsHeal = true
            }
            launch {
                heroLunge.animateTo(38f, tween(130))
                heroLunge.animateTo(0f, tween(220))
            }
            launch {
                delay(100)
                slashProgress.snapTo(0f)
                slashProgress.animateTo(1f, tween(240))
                slashProgress.snapTo(0f)
            }
            launch {
                delay(110)
                bossHitFlash.snapTo(0.45f)
                bossHitFlash.animateTo(0f, tween(280))
            }
            launch {
                delay(110)
                bossShake.animateTo(10f, tween(50))
                bossShake.animateTo(-10f, tween(50))
                bossShake.animateTo(6f, tween(50))
                bossShake.animateTo(0f, tween(70))
            }
            launch {
                floatOffsetBoss.snapTo(0f)
                floatOffsetBoss.animateTo(-36f, tween(900))
                floatingBossText = null
            }
            if (hpDelta > 0) {
                launch {
                    floatOffsetHero.snapTo(0f)
                    floatOffsetHero.animateTo(-32f, tween(900))
                    floatingHeroText = null
                }
            }
        } else if (hpDelta < 0 || battleEventType == BattleEventType.BOSS_ATTACK) {
            val loss = if (hpDelta < 0) -hpDelta else 8
            floatingHeroText = "-$loss HP"
            floatingHeroIsHeal = false
            launch {
                bossLunge.animateTo(-38f, tween(130))
                bossLunge.animateTo(0f, tween(220))
            }
            launch {
                delay(110)
                heroHitFlash.snapTo(0.45f)
                heroHitFlash.animateTo(0f, tween(280))
            }
            launch {
                delay(110)
                heroShake.animateTo(-10f, tween(50))
                heroShake.animateTo(10f, tween(50))
                heroShake.animateTo(-6f, tween(50))
                heroShake.animateTo(0f, tween(70))
            }
            launch {
                floatOffsetHero.snapTo(0f)
                floatOffsetHero.animateTo(-34f, tween(900))
                floatingHeroText = null
            }
        }
    }

    val targetHeroHpRatio = if (heroMaxHp > 0) (heroHp.toFloat() / heroMaxHp.toFloat()).coerceIn(0f, 1f) else 1f
    val targetBossHpRatio = if (bossHpMax > 0) (bossHpRemaining.toFloat() / bossHpMax.toFloat()).coerceIn(0f, 1f) else 0f
    val heroHpRatio by animateFloatAsState(
        targetValue = targetHeroHpRatio,
        animationSpec = tween(420, easing = FastOutSlowInEasing),
        label = "stageHeroHp",
    )
    val bossHpRatio by animateFloatAsState(
        targetValue = targetBossHpRatio,
        animationSpec = tween(420, easing = FastOutSlowInEasing),
        label = "stageBossHp",
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFFF7F6F1),
        border = BorderStroke(1.dp, extended.border),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp),
            ) {
                // Subtle ambient drifting embers behind sprites
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val embers = listOf(
                        Triple(0.14f, 0.25f, Color(0x55C87D1A)),
                        Triple(0.32f, 0.65f, Color(0x441A7F64)),
                        Triple(0.50f, 0.15f, Color(0x55E08E45)),
                        Triple(0.68f, 0.80f, Color(0x441A7F64)),
                        Triple(0.84f, 0.40f, Color(0x55C94B43)),
                        Triple(0.24f, 0.90f, Color(0x44C87D1A)),
                    )
                    embers.forEach { (xFrac, phaseOffset, color) ->
                        val progress = (particlePhase + phaseOffset) % 1f
                        val x = size.width * xFrac + (kotlin.math.sin(progress * Math.PI * 2.0).toFloat() * 10f)
                        val y = size.height * (1f - progress)
                        val alpha = kotlin.math.sin(progress * Math.PI).toFloat().coerceIn(0f, 1f)
                        drawCircle(
                            color = color.copy(alpha = color.alpha * alpha),
                            radius = 5f + (1f - alpha) * 2f,
                            center = Offset(x, y),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Player avatar sprite
                    Box(
                        modifier = Modifier
                            .size(118.dp)
                            .offset {
                                IntOffset(
                                    x = (heroLunge.value + heroShake.value).roundToInt(),
                                    y = heroBob.roundToInt(),
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(id = heroDrawableForClass(avatarClass)),
                            contentDescription = "$avatarName sprite",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                        if (heroHitFlash.value > 0.01f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(extended.boss.copy(alpha = heroHitFlash.value)),
                            )
                        }
                    }

                    // Boss sprite
                    Box(
                        modifier = Modifier
                            .size(124.dp)
                            .offset {
                                IntOffset(
                                    x = (bossLunge.value + bossShake.value).roundToInt(),
                                    y = bossBob.roundToInt(),
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(id = bossDrawableForCampaign(campaignId)),
                            contentDescription = "$bossName sprite",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                        if (bossHitFlash.value > 0.01f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(extended.boss.copy(alpha = bossHitFlash.value)),
                            )
                        }
                    }
                }

                // Slash flash arc across the center
                if (slashProgress.value > 0.01f) {
                    val slashColor = MaterialTheme.colorScheme.secondary
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val t = slashProgress.value
                        val start = Offset(size.width * 0.36f, size.height * 0.2f)
                        val end = Offset(size.width * (0.36f + 0.32f * t), size.height * (0.2f + 0.62f * t))
                        drawLine(
                            color = slashColor.copy(alpha = (1f - t).coerceIn(0f, 1f)),
                            start = start,
                            end = end,
                            strokeWidth = 10f,
                            cap = StrokeCap.Round,
                        )
                    }
                }

                // Floating hero popup
                val heroPopup = floatingHeroText
                if (heroPopup != null) {
                    Text(
                        text = heroPopup,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 28.dp, top = 8.dp)
                            .offset { IntOffset(0, floatOffsetHero.value.roundToInt()) }
                            .alpha((1f + floatOffsetHero.value / 42f).coerceIn(0f, 1f)),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (floatingHeroIsHeal) Color(0xFF1A7F64) else Color(0xFFC94B43),
                    )
                }

                // Floating boss popup
                val bossPopup = floatingBossText
                if (bossPopup != null) {
                    Text(
                        text = bossPopup,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(end = 24.dp, top = 8.dp)
                            .offset { IntOffset(0, floatOffsetBoss.value.roundToInt()) }
                            .alpha((1f + floatOffsetBoss.value / 42f).coerceIn(0f, 1f)),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFFC94B43),
                    )
                }
            }

            // Dual HP bars under both characters
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = avatarName,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFF1A1D1B),
                        )
                        Text(
                            text = "$heroHp/$heroMaxHp",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF1A7F64),
                        )
                    }
                    LinearProgressIndicator(
                        progress = { heroHpRatio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = Color(0xFF1A7F64),
                        trackColor = Color(0xFFD2EFE6),
                        strokeCap = StrokeCap.Round,
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = bossName,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFF1A1D1B),
                            textAlign = TextAlign.Start,
                        )
                        Text(
                            text = "$bossHpRemaining/$bossHpMax",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFC94B43),
                        )
                    }
                    LinearProgressIndicator(
                        progress = { bossHpRatio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = Color(0xFFC94B43),
                        trackColor = Color(0xFFF9DDDB),
                        strokeCap = StrokeCap.Round,
                    )
                }
            }
        }
    }
}
