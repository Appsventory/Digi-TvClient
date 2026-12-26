package com.appsventory.digiapps.digitv.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.appsventory.digiapps.digitv.Channel
import com.appsventory.digiapps.digitv.ui.theme.AppColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val LONG_PRESS_THRESHOLD_MS = 500L
private val CardShape = RoundedCornerShape(12.dp)

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun ChannelCard(
    channel: Channel,
    isOnline: Boolean? = null,
    nowTitle: String? = null,
    isFavorite: Boolean = false,
    onClick: () -> Unit,
    onLongPress: (() -> Unit)? = null,
    onLongPressKeyReleased: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val label = when (isOnline) {
        true -> "LIVE"
        false -> "OFF"
        null -> "LIVE"
    }
    val labelColor = when (isOnline) {
        false -> AppColors.TextMuted
        else -> AppColors.Live
    }
    val scope = rememberCoroutineScope()
    var longPressJob by remember { mutableStateOf<Job?>(null) }
    var longPressFired by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.onPreviewKeyEvent { event ->
            if (onLongPress == null) return@onPreviewKeyEvent false
            val isCenterKey = event.key == Key.DirectionCenter ||
                event.key == Key.Enter ||
                event.key == Key.NumPadEnter
            if (!isCenterKey) return@onPreviewKeyEvent false
            when (event.type) {
                KeyEventType.KeyDown -> {
                    if (longPressJob == null) {
                        longPressFired = false
                        longPressJob = scope.launch {
                            delay(LONG_PRESS_THRESHOLD_MS)
                            longPressFired = true
                            onLongPress()
                        }
                    }
                    false
                }
                KeyEventType.KeyUp -> {
                    longPressJob?.cancel()
                    longPressJob = null
                    val fired = longPressFired
                    longPressFired = false
                    if (fired) onLongPressKeyReleased?.invoke()
                    fired
                }
                else -> false
            }
        }
    ) {
        Card(
            onClick = onClick,
            modifier = Modifier.aspectRatio(16f / 9f),
            colors = CardDefaults.colors(containerColor = AppColors.SurfaceVariant),
            scale = CardDefaults.scale(focusedScale = 1.05f),
            border = CardDefaults.border(
                focusedBorder = Border(
                    border = BorderStroke(2.5.dp, Color.White),
                    shape = CardShape
                )
            ),
            shape = CardDefaults.shape(shape = CardShape)
        ) {
            Box(modifier = Modifier.fillMaxSize().background(AppColors.SurfaceVariant)) {
                ChannelLogoImage(
                    url = channel.thumbnail,
                    name = channel.name,
                    modifier = Modifier.fillMaxSize(),
                    // ruang bawah lebih besar supaya logo tidak tertimpa nama channel
                    logoPadding = PaddingValues(start = 13.dp, end = 13.dp, top = 13.dp, bottom = 20.dp)
                )

                // Bottom gradient for legibility
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))
                            )
                        )
                )

                // Channel name + now playing
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = channel.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = AppColors.TextPrimary,
                        maxLines = 1
                    )
                    if (!nowTitle.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = nowTitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = AppColors.TextSecondary,
                            maxLines = 1
                        )
                    }
                }

                // LIVE / OFF badge — quiet, top-start
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .background(labelColor.copy(alpha = 0.92f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isOnline != false) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .background(Color.White, CircleShape)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }

                // Favorite star — minimal
                if (isFavorite) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                            .padding(5.dp)
                    ) {
                        Text(
                            text = "★",
                            color = AppColors.FavoriteYellow,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}
