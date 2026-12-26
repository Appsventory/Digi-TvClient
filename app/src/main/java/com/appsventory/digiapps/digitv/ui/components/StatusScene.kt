package com.appsventory.digiapps.digitv.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.appsventory.digiapps.digitv.R
import com.appsventory.digiapps.digitv.ui.theme.NunitoFamily
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** One storybook scene per situation: a pastel landscape plus Digi, the TV mascot, with a matching face. */
enum class SceneKind(
    @DrawableRes val background: Int,
    @DrawableRes val mascot: Int,
    val accent: Color
) {
    PENDING(R.drawable.bg_scene_pending, R.drawable.digi_pending, Color(0xFFE8731F)),
    SUSPENDED(R.drawable.bg_scene_suspended, R.drawable.digi_suspended, Color(0xFF6B54DB)),
    BLOCKED(R.drawable.bg_scene_blocked, R.drawable.digi_blocked, Color(0xFFD93F5C)),
    REVOKED(R.drawable.bg_scene_revoked, R.drawable.digi_revoked, Color(0xFF2478D6)),
    EMPTY(R.drawable.bg_scene_empty, R.drawable.digi_empty, Color(0xFF138F6C)),
    OFFLINE(R.drawable.bg_scene_offline, R.drawable.digi_offline, Color(0xFF6B54DB)),
    LOADING(R.drawable.bg_scene_loading, R.drawable.digi_loading, Color(0xFF2478D6))
}

private val Ink = Color(0xFF2B2350)
private val InkSoft = Color(0xFF5B5578)
private val InkMuted = Color(0xFF8A84A3)

/**
 * Full-screen status scene. The card always sits on the left and Digi on the right, so every
 * state (pending, suspended, blocked, revoked, empty catalog, offline, loading) looks like one family.
 * When there is a primary button it takes the initial D-pad focus.
 */
@Composable
fun StatusScene(
    kind: SceneKind,
    eyebrow: String,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    nextStep: String? = null,
    detail: String? = null,
    primaryLabel: String? = null,
    onPrimary: (() -> Unit)? = null,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
    showLoadingDots: Boolean = false,
    /** Matikan awan melintas & Digi melayang di TV box murah agar tidak patah-patah. */
    animationsEnabled: Boolean = true
) {
    val primaryFocus = remember { FocusRequester() }
    val hasPrimary = primaryLabel != null && onPrimary != null
    if (hasPrimary) {
        LaunchedEffect(kind) {
            delay(120)
            runCatching { primaryFocus.requestFocus() }
        }
    }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val cardWidth = minOf(520.dp, maxWidth * 0.54f)
        val mascotSize = minOf(300.dp, maxWidth * 0.30f)

        Image(
            painter = painterResource(kind.background),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        if (animationsEnabled) {
            DriftingCloud(screenWidth = maxWidth)
        } else {
            // Awan statis di posisi tengah-kiri — tidak digambar ulang tiap frame.
            Image(
                painter = painterResource(R.drawable.scene_cloud),
                contentDescription = null,
                modifier = Modifier
                    .size(width = 220.dp, height = 110.dp)
                    .offset(x = maxWidth * 0.12f, y = 36.dp)
                    .graphicsLayer { alpha = 0.9f }
            )
        }

        FloatingMascot(
            kind = kind,
            size = mascotSize,
            animationsEnabled = animationsEnabled,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = maxWidth * 0.06f, top = 24.dp)
        )

        val cardShape = RoundedCornerShape(32.dp)
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = maxWidth * 0.05f)
                .width(cardWidth)
                .shadow(28.dp, cardShape, ambientColor = Ink, spotColor = Ink)
                .clip(cardShape)
                .background(Color.White.copy(alpha = 0.94f))
                .padding(horizontal = 28.dp, vertical = 26.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            EyebrowPill(text = eyebrow, accent = kind.accent)
            Text(
                text = title,
                fontFamily = NunitoFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 32.sp,
                lineHeight = 38.sp,
                color = Ink
            )
            Text(
                text = message,
                fontFamily = NunitoFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                lineHeight = 24.sp,
                color = InkSoft
            )
            if (nextStep != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(kind.accent.copy(alpha = 0.12f))
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = nextStep,
                        fontFamily = NunitoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = Ink
                    )
                }
            }
            if (detail != null) {
                Text(
                    text = detail,
                    fontFamily = NunitoFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = InkMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (showLoadingDots) BouncingDots(color = kind.accent)
            if (hasPrimary) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ScenePillButton(
                        label = primaryLabel.orEmpty(),
                        accent = kind.accent,
                        filled = true,
                        onClick = { onPrimary?.invoke() },
                        modifier = Modifier.focusRequester(primaryFocus)
                    )
                    if (secondaryLabel != null && onSecondary != null) {
                        ScenePillButton(
                            label = secondaryLabel,
                            accent = kind.accent,
                            filled = false,
                            onClick = onSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EyebrowPill(text: String, accent: Color) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.16f))
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(Modifier.size(9.dp).clip(CircleShape).background(accent))
        Text(
            text = text,
            fontFamily = NunitoFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 13.sp,
            color = accent
        )
    }
}

/** Pill button with a clear TV focus state: it grows, gets a dark ring, and the outlined one fills in. */
@Composable
private fun ScenePillButton(
    label: String,
    accent: Color,
    filled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.08f else 1f, tween(140), label = "pillScale")
    val solid = filled || focused
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged { focused = it.isFocused }
            .clip(CircleShape)
            .background(if (solid) accent else Color.White)
            .border(
                width = if (focused) 3.dp else 2.dp,
                color = if (focused) Ink else accent.copy(alpha = 0.5f),
                shape = CircleShape
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 26.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontFamily = NunitoFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 15.sp,
            color = if (solid) Color.White else accent
        )
    }
}

@Composable
private fun FloatingMascot(
    kind: SceneKind,
    size: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    animationsEnabled: Boolean = true
) {
    if (!animationsEnabled) {
        Box(modifier.size(size)) {
            Image(
                painter = painterResource(kind.mascot),
                contentDescription = null,
                modifier = Modifier.fillMaxSize()
            )
        }
        return@FloatingMascot
    }
    val transition = rememberInfiniteTransition(label = "mascot")
    val bob by transition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "mascotBob"
    )
    val sway by transition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "mascotSway"
    )
    Box(modifier.size(size)) {
        Image(
            painter = painterResource(kind.mascot),
            contentDescription = null,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = bob * 10.dp.toPx()
                    rotationZ = sway * 2f
                    transformOrigin = TransformOrigin(0.5f, 1f)
                }
        )
        if (kind == SceneKind.SUSPENDED) SleepyZs(size = size)
    }
}

/** Three "Z"s that float up from Digi while the account is paused. */
@Composable
private fun SleepyZs(size: androidx.compose.ui.unit.Dp) {
    val transition = rememberInfiniteTransition(label = "zzz")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3000, easing = LinearEasing)),
        label = "zzzProgress"
    )
    val density = LocalDensity.current
    val sizePx = with(density) { size.toPx() }
    val rise = with(density) { 70.dp.toPx() }
    val drift = with(density) { 28.dp.toPx() }
    repeat(3) { index ->
        Text(
            text = "Z",
            fontFamily = NunitoFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = (20 + index * 8).sp,
            color = Color.White,
            modifier = Modifier
                .offset {
                    val phase = (progress + index * 0.33f) % 1f
                    IntOffset((sizePx * 0.70f + phase * drift).toInt(), (sizePx * 0.16f - phase * rise).toInt())
                }
                .graphicsLayer {
                    val phase = (progress + index * 0.33f) % 1f
                    alpha = sin(phase * PI.toFloat()).coerceIn(0f, 1f)
                }
        )
    }
}

/** A cloud that drifts slowly across the sky, so the scene is never completely still. */
@Composable
private fun DriftingCloud(screenWidth: androidx.compose.ui.unit.Dp) {
    val transition = rememberInfiniteTransition(label = "cloud")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(80_000, easing = LinearEasing)),
        label = "cloudProgress"
    )
    val density = LocalDensity.current
    val widthPx = with(density) { screenWidth.toPx() }
    val cloudPx = with(density) { 220.dp.toPx() }
    val topPx = with(density) { 36.dp.roundToPx() }
    Image(
        painter = painterResource(R.drawable.scene_cloud),
        contentDescription = null,
        modifier = Modifier
            .size(width = 220.dp, height = 110.dp)
            .offset { IntOffset((-cloudPx + progress * (widthPx + cloudPx)).toInt(), topPx) }
            .graphicsLayer { alpha = 0.9f }
    )
}

@Composable
private fun BouncingDots(color: Color) {
    val transition = rememberInfiniteTransition(label = "dots")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing)),
        label = "dotsProgress"
    )
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
        repeat(3) { index ->
            Box(
                Modifier
                    .size(14.dp)
                    .graphicsLayer {
                        val phase = (progress + index * 0.18f) % 1f
                        translationY = -abs(sin(phase * PI.toFloat())) * 12.dp.toPx()
                    }
                    .clip(CircleShape)
                    .background(color.copy(alpha = 1f - index * 0.22f))
            )
        }
    }
}
