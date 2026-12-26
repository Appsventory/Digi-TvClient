package com.appsventory.digiapps.digitv.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.appsventory.digiapps.digitv.ui.theme.NunitoFamily

/** Gradient (light, dark) and the deeper ink colour used for the initials on the white plate. */
private class LogoPalette(val light: Color, val dark: Color, val ink: Color)

private val LogoPalettes = listOf(
    LogoPalette(Color(0xFFFFB88C), Color(0xFFFF7A59), Color(0xFFB8480F)),
    LogoPalette(Color(0xFFB9A9FF), Color(0xFF7A63E8), Color(0xFF4B35B8)),
    LogoPalette(Color(0xFFFF9AA8), Color(0xFFE8506B), Color(0xFFB3304A)),
    LogoPalette(Color(0xFF8FD0FF), Color(0xFF2F8FE8), Color(0xFF1D5FB0)),
    LogoPalette(Color(0xFF8FEAC5), Color(0xFF1FAE86), Color(0xFF0B7A5C)),
    LogoPalette(Color(0xFFFFD27A), Color(0xFFF29A2E), Color(0xFFA8600A)),
    LogoPalette(Color(0xFF7EE0E8), Color(0xFF2AA9C2), Color(0xFF0F7487)),
    LogoPalette(Color(0xFFF5A6E8), Color(0xFFC74BC0), Color(0xFF8E2F88))
)

/**
 * Up to two letters that stand for a channel: first letters of the first two words ("Kompas TV" -> "KT"),
 * or the first letter plus a trailing digit ("Trans7" -> "T7"), or the first two letters ("RCTI" -> "RC").
 */
internal fun channelInitials(name: String): String {
    val words = name.trim().split(Regex("\\s+")).map { word -> word.filter { it.isLetterOrDigit() } }.filter { it.isNotEmpty() }
    if (words.isEmpty()) return "TV"
    val letters = when {
        words.size >= 2 -> "${words[0].first()}${words[1].first()}"
        words[0].length >= 2 && words[0].last().isDigit() -> "${words[0].first()}${words[0].last()}"
        else -> words[0].take(2)
    }
    return letters.uppercase()
}

/** The same channel name always gets the same colours, so a channel keeps its look between launches. */
internal fun channelPaletteIndex(name: String, paletteSize: Int = LogoPalettes.size): Int {
    val hash = name.trim().lowercase().hashCode()
    return ((hash % paletteSize) + paletteSize) % paletteSize
}

/**
 * Logo for a channel that has none (or whose logo has not loaded yet): a soft gradient with a white
 * plate carrying the channel's initials. [compact] keeps the plate in the upper part, clear of the name
 * text that cards draw along the bottom; the player poster uses the centred layout.
 */
@Composable
fun DefaultChannelLogo(name: String, modifier: Modifier = Modifier, compact: Boolean = true) {
    val palette = LogoPalettes[channelPaletteIndex(name)]
    BoxWithConstraints(modifier.background(Brush.linearGradient(listOf(palette.light, palette.dark)))) {
        Canvas(Modifier.fillMaxSize()) {
            val side = size.minDimension
            drawCircle(Color.White.copy(alpha = 0.16f), radius = side * 0.42f, center = Offset(size.width * 0.88f, size.height * 0.12f))
            drawCircle(Color.White.copy(alpha = 0.12f), radius = side * 0.30f, center = Offset(size.width * 0.10f, size.height * 0.92f))
            drawCircle(Color.White.copy(alpha = 0.10f), radius = side * 0.14f, center = Offset(size.width * 0.20f, size.height * 0.18f))
        }
        val side = minOf(maxWidth, maxHeight)
        val plate = minOf(side * (if (compact) 0.42f else 0.46f), 200.dp)
        val plateModifier = if (compact) {
            Modifier.align(Alignment.TopCenter).padding(top = maxHeight * 0.10f)
        } else {
            Modifier.align(Alignment.Center)
        }
        Box(
            modifier = plateModifier
                .size(plate)
                .clip(RoundedCornerShape(plate * 0.26f))
                .background(Color.White.copy(alpha = 0.94f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = channelInitials(name),
                fontFamily = NunitoFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = with(LocalDensity.current) { (plate * 0.44f).toSp() },
                color = palette.ink
            )
        }
    }
}

/** Shows the channel's own logo when it loads; until then (and when there is none) the default logo. */
@Composable
fun ChannelLogoImage(
    url: String,
    name: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
    logoPadding: PaddingValues = PaddingValues(8.dp)
) {
    var loaded by remember(url) { mutableStateOf(false) }
    val background = remember(url) {
        runCatching { Color(android.graphics.Color.parseColor("#" + url.substringAfterLast('#', ""))) }.getOrNull()
    }
    Box(if (loaded && background != null) modifier.background(background) else modifier) {
        if (!loaded) DefaultChannelLogo(name = name, modifier = Modifier.fillMaxSize())
        if (url.isNotBlank()) {
            AsyncImage(
                model = url,
                contentDescription = name,
                contentScale = contentScale,
                onSuccess = { loaded = true },
                modifier = Modifier.fillMaxSize().padding(logoPadding)
            )
        }
    }
}
