package com.habital.app.ui.campaign

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.habital.app.R

@Composable
internal fun BossSpriteView(
    campaignId: String,
    damageDealtTotal: Int,
    accentColor: Color,
    isDefeated: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 112.dp,
) {
    val drawableRes = when {
        campaignId.startsWith("winter_prologue") -> R.drawable.boss_winter_prologue
        campaignId.startsWith("expedition_") -> R.drawable.boss_expedition_2027
        else -> R.drawable.habital_emblem
    }

    val infiniteTransition = rememberInfiniteTransition(label = "bossIdle")
    val idleOffsetY by infiniteTransition.animateFloat(
        initialValue = -3f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "idleBob",
    )

    val shakeX = remember { Animatable(0f) }
    val hitFlashAlpha = remember { Animatable(0f) }
    var previousDamage by remember(campaignId) { mutableIntStateOf(damageDealtTotal) }

    LaunchedEffect(damageDealtTotal) {
        if (damageDealtTotal > previousDamage) {
            hitFlashAlpha.snapTo(0.45f)
            hitFlashAlpha.animateTo(0f, tween(durationMillis = 260, easing = LinearEasing))
            shakeX.animateTo(10f, tween(45))
            shakeX.animateTo(-10f, tween(45))
            shakeX.animateTo(6f, tween(40))
            shakeX.animateTo(0f, tween(40))
        }
        previousDamage = damageDealtTotal
    }

    val shape = RoundedCornerShape(18.dp)

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                translationY = if (isDefeated) 0f else idleOffsetY
                translationX = shakeX.value
                alpha = if (isDefeated) 0.5f else 1f
            }
            .clip(shape)
            .background(Color(0xFFF7F6F1))
            .border(
                width = 2.dp,
                color = accentColor.copy(alpha = if (isDefeated) 0.35f else 0.75f),
                shape = shape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(id = drawableRes),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        if (hitFlashAlpha.value > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.error.copy(alpha = hitFlashAlpha.value)),
            )
        }
    }
}
