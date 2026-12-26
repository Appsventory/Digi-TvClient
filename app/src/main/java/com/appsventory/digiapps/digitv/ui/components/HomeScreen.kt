package com.appsventory.digiapps.digitv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.appsventory.digiapps.digitv.Channel
import com.appsventory.digiapps.digitv.data.BufferDelayRange
import com.appsventory.digiapps.digitv.data.EpgRepository
import com.appsventory.digiapps.digitv.data.StreamChecker
import com.appsventory.digiapps.digitv.data.VideoQuality
import com.appsventory.digiapps.digitv.ui.components.ChannelActionMenu
import com.appsventory.digiapps.digitv.ui.components.ChannelCard
import com.appsventory.digiapps.digitv.ui.components.VideoPlayer
import com.appsventory.digiapps.digitv.ui.theme.AppColors
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val PagePadding = 52.dp
private val SectionGap = 36.dp
private val CardGap = 16.dp
private val HeroShape = RoundedCornerShape(16.dp)

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun HomeScreen(
    continueWatching: List<Channel>,
    popular: List<Channel>,
    favorites: List<Channel> = emptyList(),
    epgClockTick: Int = 0,
    videoQuality: VideoQuality = VideoQuality.DEFAULT,
    bufferDelaySeconds: Int = BufferDelayRange.DEFAULT_SECONDS,
    favoriteIds: List<String> = emptyList(),
    onToggleFavorite: (Channel) -> Unit = {},
    onHideChannel: (Channel) -> Unit = {},
    onChannelClick: (Channel) -> Unit,
    onSettingsClick: () -> Unit = {},
    onAllChannelClick: () -> Unit = {}
) {
    val heroFocusRequester = remember { FocusRequester() }
    var longPressedChannel by remember { mutableStateOf<Channel?>(null) }
    var menuReadyToFocus by remember { mutableStateOf(false) }
    val currentTime = remember {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    }

    LaunchedEffect(Unit) {
        delay(400)
        if (continueWatching.isNotEmpty()) heroFocusRequester.requestFocus()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.Background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = PagePadding, end = PagePadding, top = 28.dp)
            ) {
                HomeHeader(
                    currentTime = currentTime,
                    onSettingsClick = onSettingsClick,
                    onAllChannelClick = onAllChannelClick
                )
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(
                    start = PagePadding,
                    end = PagePadding,
                    top = 24.dp,
                    bottom = 48.dp
                ),
                verticalArrangement = Arrangement.spacedBy(SectionGap)
            ) {
                if (continueWatching.isNotEmpty()) {
                    item {
                        HomeHero(
                            channel = continueWatching.first(),
                            epgClockTick = epgClockTick,
                            videoQuality = videoQuality,
                            bufferDelaySeconds = bufferDelaySeconds,
                            focusRequester = heroFocusRequester,
                            onClick = { onChannelClick(continueWatching.first()) }
                        )
                    }
                }

                item {
                    ChannelSection(
                        title = "Semua Channel",
                        subtitle = "Channel yang tersedia",
                        channels = popular,
                        favoriteIds = favoriteIds,
                        epgClockTick = epgClockTick,
                        emptyText = "Belum ada channel tersedia.",
                        onChannelClick = onChannelClick,
                        onLongPress = {
                            menuReadyToFocus = false
                            longPressedChannel = it
                        },
                        onLongPressKeyReleased = { menuReadyToFocus = true }
                    )
                }

                item {
                    if (favorites.isNotEmpty()) {
                        ChannelSection(
                            title = "Favorit",
                            subtitle = "${favorites.size} channel tersimpan",
                            channels = favorites,
                            favoriteIds = favoriteIds,
                            epgClockTick = epgClockTick,
                            emptyText = "",
                            onChannelClick = onChannelClick,
                            onLongPress = {
                                menuReadyToFocus = false
                                longPressedChannel = it
                            },
                            onLongPressKeyReleased = { menuReadyToFocus = true }
                        )
                    } else {
                        EmptyFavoriteSection()
                    }
                }
            }
        }

        longPressedChannel?.let { channel ->
            ChannelActionMenu(
                channel = channel,
                isFavorite = channel.id in favoriteIds,
                readyToFocus = menuReadyToFocus,
                onToggleFavorite = { onToggleFavorite(channel) },
                onHideChannel = { onHideChannel(channel) },
                onDismiss = { longPressedChannel = null }
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun HomeHeader(
    currentTime: String,
    onSettingsClick: () -> Unit,
    onAllChannelClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Brand
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(AppColors.Primary),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "D",
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "DigiTV",
                    color = AppColors.TextPrimary,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Televisi untuk rumah Anda",
                    color = AppColors.TextMuted,
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }

        // Time + LIVE indicator
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = currentTime,
                color = AppColors.TextPrimary,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = "LIVE TV",
                color = AppColors.Primary,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium
            )
        }

        Spacer(modifier = Modifier.width(28.dp))

        HomeHeaderButton(label = "Channel", onClick = onAllChannelClick)
        Spacer(modifier = Modifier.width(10.dp))
        HomeHeaderButton(label = "Pengaturan", onClick = onSettingsClick)
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun HomeHeaderButton(label: String, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(10.dp)

    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (focused) AppColors.SurfaceFocus else AppColors.Surface)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) Color.White else AppColors.BorderSubtle,
                shape = shape
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp)
    ) {
        Text(
            text = label,
            color = if (focused) AppColors.TextPrimary else AppColors.TextSecondary,
            style = MaterialTheme.typography.labelLarge
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun HomeHero(
    channel: Channel,
    epgClockTick: Int,
    videoQuality: VideoQuality,
    bufferDelaySeconds: Int,
    focusRequester: FocusRequester,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val nowNext = remember(channel.tvgId, epgClockTick) {
        EpgRepository.nowNext(channel.tvgId)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(280.dp)
            .focusRequester(focusRequester)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .onKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) {
                    when (event.key) {
                        Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                            onClick()
                            true
                        }
                        else -> false
                    }
                } else false
            }
            .clickable(onClick = onClick)
            .clip(HeroShape)
            .background(Color.Black)
            .border(
                width = if (focused) 2.5.dp else 0.dp,
                color = if (focused) Color.White else Color.Transparent,
                shape = HeroShape
            )
    ) {
        // Live preview
        VideoPlayer(
            url = channel.streamUrl,
            posterUrl = channel.thumbnail,
            posterTitle = channel.name,
            modifier = Modifier.fillMaxSize(),
            muted = true,
            rounded = false,
            quality = videoQuality,
            bufferDelaySeconds = bufferDelaySeconds
        )

        // Left gradient for text legibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.90f),
                            Color.Black.copy(alpha = 0.55f),
                            Color.Black.copy(alpha = 0.15f),
                            Color.Transparent
                        )
                    )
                )
        )
        // Bottom subtle gradient
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.08f),
                            Color.Black.copy(alpha = 0.28f)
                        )
                    )
                )
        )

        // Content
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(440.dp)
                .padding(start = 36.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "Lanjut menonton",
                color = AppColors.Primary,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = channel.name,
                color = Color.White,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (channel.group.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = channel.group.replace(";", " · "),
                    color = Color.White.copy(alpha = 0.68f),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(14.dp))
            if (channel.isLive) {
                LiveBadge()
                Spacer(Modifier.height(12.dp))
            }
            nowNext.now?.let { program ->
                Text(
                    text = "Sedang tayang",
                    color = Color.White.copy(alpha = 0.50f),
                    style = MaterialTheme.typography.labelMedium
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = program.title,
                    color = Color.White,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(6.dp))
            }
            nowNext.next?.let { program ->
                Text(
                    text = "Berikutnya · ${program.title}",
                    color = Color.White.copy(alpha = 0.55f),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(20.dp))

            // Primary action
            val btnShape = RoundedCornerShape(10.dp)
            Row(
                modifier = Modifier
                    .clip(btnShape)
                    .background(if (focused) Color.White else AppColors.Primary)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "▶",
                    color = if (focused) Color.Black else Color.White,
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Lanjutkan",
                    color = if (focused) Color.Black else Color.White,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Subtle focus wash
        if (focused) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = 0.03f))
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun ChannelSection(
    title: String,
    subtitle: String,
    channels: List<Channel>,
    favoriteIds: List<String>,
    epgClockTick: Int,
    emptyText: String,
    onChannelClick: (Channel) -> Unit,
    onLongPress: (Channel) -> Unit,
    onLongPressKeyReleased: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom
        ) {
            Column {
                Text(
                    text = title,
                    color = AppColors.TextPrimary,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold
                )
                if (subtitle.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = subtitle,
                        color = AppColors.TextMuted,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (channels.isEmpty()) {
            Text(
                text = emptyText,
                color = AppColors.TextMuted,
                style = MaterialTheme.typography.bodyMedium
            )
            return
        }

        // Horizontal padding gives room for focusedScale + border so left/right edges are not clipped
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(CardGap),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
        ) {
            itemsIndexed(
                items = channels,
                key = { _, channel -> channel.id }
            ) { _, channel ->
                var isOnline by remember(channel.id) { mutableStateOf<Boolean?>(null) }
                LaunchedEffect(channel.streamUrl) {
                    delay(400)
                    isOnline = StreamChecker.isAvailable(channel.streamUrl)
                }
                val nowTitle = remember(channel.tvgId, epgClockTick) {
                    EpgRepository.nowNext(channel.tvgId).now?.title
                }
                ChannelCard(
                    channel = channel,
                    isOnline = isOnline,
                    nowTitle = nowTitle,
                    isFavorite = channel.id in favoriteIds,
                    onClick = { onChannelClick(channel) },
                    onLongPress = { onLongPress(channel) },
                    onLongPressKeyReleased = onLongPressKeyReleased,
                    modifier = Modifier.width(220.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun EmptyFavoriteSection() {
    Column {
        Text(
            text = "Favorit",
            color = AppColors.TextPrimary,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Channel favorit Anda akan muncul di sini.",
            color = AppColors.TextMuted,
            style = MaterialTheme.typography.labelMedium
        )
        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(AppColors.Surface)
                .border(1.dp, AppColors.BorderSubtle, RoundedCornerShape(12.dp))
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "★",
                color = AppColors.FavoriteYellow,
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "Tekan & tahan OK pada channel untuk menambahkan ke favorit.",
                color = AppColors.TextSecondary,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun LiveBadge() {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(AppColors.Live.copy(alpha = 0.14f))
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(AppColors.Live)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "LIVE",
            color = AppColors.Live,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}
