package com.appsventory.digiapps.digitv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import android.view.KeyEvent as AndroidKeyEvent
import com.appsventory.digiapps.digitv.Channel
import com.appsventory.digiapps.digitv.ChannelSource
import com.appsventory.digiapps.digitv.PlayerKeyBridge
import com.appsventory.digiapps.digitv.data.BufferDelayRange
import com.appsventory.digiapps.digitv.data.EpgRepository
import com.appsventory.digiapps.digitv.data.StreamChecker
import com.appsventory.digiapps.digitv.data.VideoQuality
import com.appsventory.digiapps.digitv.data.digitv.DigiApiResult
import com.appsventory.digiapps.digitv.ui.components.ChannelActionMenu
import com.appsventory.digiapps.digitv.ui.components.VideoPlayer
import com.appsventory.digiapps.digitv.ui.theme.AppColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun PlayerScreen(
    channel: Channel,
    allChannels: List<Channel>,
    epgClockTick: Int = 0,
    videoQuality: VideoQuality = VideoQuality.DEFAULT,
    bufferDelaySeconds: Int = BufferDelayRange.DEFAULT_SECONDS,
    isFavorite: Boolean = false,
    favoriteIds: List<String> = emptyList(),
    onToggleFavorite: () -> Unit = {},
    onToggleFavoriteFor: (Channel) -> Unit = {},
    onHideChannel: (Channel) -> Unit = {},
    canReportIssue: Boolean = false,
    onReportIssue: suspend (category: String, sourceKey: String) -> DigiApiResult<Int> = { _, _ ->
        DigiApiResult(success = false, code = "REPORT_UNAVAILABLE", message = "Laporan tidak tersedia.")
    },
    onChannelClick: (Channel) -> Unit,
    onBack: () -> Unit
) {
    var longPressedChannel by remember { mutableStateOf<Channel?>(null) }
    var showChannelList by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var isSubmittingReport by remember { mutableStateOf(false) }
    var reportStatus by remember { mutableStateOf<String?>(null) }
    var reportSent by remember { mutableStateOf(false) }
    var menuHasFocus by remember { mutableStateOf(false) }
    var showChannelInfoBanner by remember { mutableStateOf(false) }
    var numberEntry by remember { mutableStateOf("") }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val rootFocusRequester = remember { FocusRequester() }
    val currentChannelFocusRequester = remember { FocusRequester() }
    val menuFocusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()
    val currentIndex = allChannels.indexOfFirst { it.id == channel.id }.coerceAtLeast(0)
    val bannerNowTitle = remember(channel.tvgId, epgClockTick, showChannelInfoBanner) {
        EpgRepository.nowNext(channel.tvgId).now?.title
    }
    val playbackSources = remember(channel.id, channel.sources, channel.streamUrl, channel.sourceKey) {
        val configuredSources = channel.sources
            .filter { it.streamUrl.isNotBlank() }
            .sortedBy { it.priority }
            .distinctBy { it.streamUrl }
        if (configuredSources.isNotEmpty()) {
            configuredSources
        } else if (channel.streamUrl.isNotBlank()) {
            listOf(
                ChannelSource(
                    sourceKey = channel.sourceKey,
                    label = "",
                    streamUrl = channel.streamUrl,
                    priority = 0
                )
            )
        } else {
            emptyList()
        }
    }
    var activeSourceIndex by remember(channel.id, playbackSources) { mutableStateOf(0) }
    val activeSource = playbackSources.getOrNull(activeSourceIndex)
    val playbackUrl = activeSource?.streamUrl
    fun zapToRelative(delta: Int) {
        if (allChannels.isEmpty()) return
        val next = (currentIndex + delta).floorMod(allChannels.size)
        if (next != currentIndex) {
            onChannelClick(allChannels[next])
            showChannelList = false
            showChannelInfoBanner = true
        }
    }

    fun tryZapToNumber(raw: String) {
        val num = raw.toIntOrNull() ?: return
        // 1-based display index: tombol 1 = channel pertama di daftar.
        val idx = (num - 1).coerceIn(0, allChannels.lastIndex)
        if (allChannels.isNotEmpty()) {
            onChannelClick(allChannels[idx])
            showChannelList = false
            showChannelInfoBanner = true
        }
        numberEntry = ""
    }

    // Snapshot terbaru untuk handler Activity (dispatchKeyEvent) — hindari closure basi.
    val showChannelListState = rememberUpdatedState(showChannelList)
    val showReportDialogState = rememberUpdatedState(showReportDialog)
    val longPressedState = rememberUpdatedState(longPressedChannel)
    val numberEntryState = rememberUpdatedState(numberEntry)

    /**
     * Handler bersama: Activity.dispatchKeyEvent + Compose onPreviewKeyEvent.
     * @return true jika event dikonsumsi.
     */
    fun handleRemoteKey(code: Int, action: Int, repeatCount: Int): Boolean {
        val overlaysBlocking = showReportDialogState.value || longPressedState.value != null
        val listOpen = showChannelListState.value

        // Diagnosa remote tiap merek: adb logcat -s DigiTVKey
        if (action == AndroidKeyEvent.ACTION_DOWN && repeatCount == 0) {
            android.util.Log.d("DigiTVKey", AndroidKeyEvent.keyCodeToString(code))
        }

        // D-pad: biarkan Compose fokus/panel yang mengurus (jangan cegah di Activity).
        if (code == AndroidKeyEvent.KEYCODE_DPAD_DOWN ||
            code == AndroidKeyEvent.KEYCODE_DPAD_UP ||
            code == AndroidKeyEvent.KEYCODE_DPAD_LEFT ||
            code == AndroidKeyEvent.KEYCODE_DPAD_RIGHT ||
            code == AndroidKeyEvent.KEYCODE_DPAD_CENTER ||
            code == AndroidKeyEvent.KEYCODE_ENTER ||
            code == AndroidKeyEvent.KEYCODE_BACK
        ) {
            return false
        }

        val isZapUp = code == AndroidKeyEvent.KEYCODE_CHANNEL_UP ||
            code == AndroidKeyEvent.KEYCODE_PAGE_UP ||
            code == AndroidKeyEvent.KEYCODE_MEDIA_NEXT
        val isZapDown = code == AndroidKeyEvent.KEYCODE_CHANNEL_DOWN ||
            code == AndroidKeyEvent.KEYCODE_PAGE_DOWN ||
            code == AndroidKeyEvent.KEYCODE_MEDIA_PREVIOUS
        val digit = code.toDigitCharOrNull()

        if (!isZapUp && !isZapDown && digit == null) return false

        // Hanya ACTION_DOWN; ignore repeat agar tidak loncat banyak channel.
        if (action != AndroidKeyEvent.ACTION_DOWN) return true
        if (repeatCount > 0) return true
        if (overlaysBlocking || listOpen) return true

        when {
            isZapUp -> zapToRelative(+1)
            isZapDown -> zapToRelative(-1)
            digit != null -> {
                numberEntry = (numberEntryState.value + digit).take(4)
                showChannelInfoBanner = true
            }
        }
        return true
    }

    // Daftarkan handler setiap recomposition (channel/index berubah) agar closure tidak basi.
    androidx.compose.runtime.SideEffect {
        PlayerKeyBridge.handler = { event ->
            handleRemoteKey(event.keyCode, event.action, event.repeatCount)
        }
        PlayerKeyBridge.active = true
    }
    DisposableEffect(Unit) {
        onDispose {
            PlayerKeyBridge.active = false
            PlayerKeyBridge.handler = null
        }
    }

    LaunchedEffect(Unit) {
        delay(300)
        rootFocusRequester.requestFocus()
        showChannelInfoBanner = true
    }
    LaunchedEffect(channel.id) {
        showChannelInfoBanner = true
        // Ambil kembali fokus Compose setelah ganti channel (PlayerView bisa mencuri fokus).
        delay(80)
        runCatching { rootFocusRequester.requestFocus() }
    }
    LaunchedEffect(showChannelInfoBanner, channel.id) {
        if (!showChannelInfoBanner) return@LaunchedEffect
        delay(3500)
        showChannelInfoBanner = false
    }
    LaunchedEffect(numberEntry) {
        if (numberEntry.isEmpty()) return@LaunchedEffect
        delay(1200)
        if (numberEntry.isNotEmpty()) {
            tryZapToNumber(numberEntry)
        }
    }
    LaunchedEffect(showChannelList, currentIndex) {
        if (showChannelList && allChannels.isNotEmpty()) {
            listState.scrollToItem(currentIndex)
            withFrameNanos { }
            currentChannelFocusRequester.requestFocus()
        }
    }
    BackHandler {
        if (showReportDialog) showReportDialog = false
        else if (longPressedChannel != null) longPressedChannel = null
        else if (showChannelList) {
            showChannelList = false
            rootFocusRequester.requestFocus()
        } else onBack()
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.Background)
            .focusRequester(rootFocusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                val code = event.nativeKeyEvent.keyCode
                val action = event.nativeKeyEvent.action
                val repeat = event.nativeKeyEvent.repeatCount

                // D-pad naik/turun: panel channel list (KeyUp, supaya fokus stabil).
                if (code == AndroidKeyEvent.KEYCODE_DPAD_DOWN || code == AndroidKeyEvent.KEYCODE_DPAD_UP) {
                    if (event.type == KeyEventType.KeyDown) return@onPreviewKeyEvent true
                    if (event.type != KeyEventType.KeyUp) return@onPreviewKeyEvent true
                    return@onPreviewKeyEvent when (code) {
                        AndroidKeyEvent.KEYCODE_DPAD_DOWN -> {
                            if (!showChannelList) {
                                showChannelList = true
                                true
                            } else if (menuHasFocus) {
                                currentChannelFocusRequester.requestFocus()
                                menuHasFocus = false
                                true
                            } else false
                        }
                        AndroidKeyEvent.KEYCODE_DPAD_UP -> {
                            when {
                                !showChannelList -> false
                                menuHasFocus -> {
                                    showChannelList = false
                                    menuHasFocus = false
                                    rootFocusRequester.requestFocus()
                                    true
                                }
                                else -> {
                                    menuFocusRequester.requestFocus()
                                    menuHasFocus = true
                                    true
                                }
                            }
                        }
                        else -> false
                    }
                }

                // CH± / Page / angka — logika sama dengan Activity.dispatchKeyEvent.
                handleRemoteKey(code, action, repeat)
            }
    ) {
        if (playbackUrl != null) {
            VideoPlayer(
                url = playbackUrl,
                posterUrl = channel.thumbnail,
                posterTitle = channel.name,
                modifier = Modifier.fillMaxSize(),
                muted = false,
                rounded = false,
                quality = videoQuality,
                bufferDelaySeconds = bufferDelaySeconds,
                keepScreenOn = true,
                onError = {
                    if (activeSourceIndex < playbackSources.lastIndex) {
                        activeSourceIndex += 1
                    }
                }
            )
        }
        AnimatedVisibility(
            visible = showChannelInfoBanner && !showChannelList,
            enter = fadeIn() + slideInVertically { -it / 3 },
            exit = fadeOut() + slideOutVertically { -it / 3 },
            modifier = Modifier.align(Alignment.TopStart)
        ) {
            ChannelInfoBanner(
                number = currentIndex + 1,
                name = channel.name,
                nowTitle = bannerNowTitle,
                numberEntry = numberEntry
            )
        }
        AnimatedVisibility(
            visible = numberEntry.isNotEmpty(),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 36.dp, end = 48.dp)
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.Black.copy(alpha = 0.88f))
                    .border(2.5.dp, AppColors.Primary, RoundedCornerShape(18.dp))
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "CH",
                    color = AppColors.TextSecondary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = numberEntry,
                    color = AppColors.Primary,
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Black
                )
            }
        }
        AnimatedVisibility(visible = showChannelList, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut(), modifier = Modifier.align(Alignment.BottomCenter)) {
            ChannelBottomPanel(channel = channel, allChannels = allChannels, currentIndex = currentIndex, epgClockTick = epgClockTick, isFavorite = isFavorite, favoriteIds = favoriteIds, listState = listState, canReportIssue = canReportIssue, channelFocusRequester = currentChannelFocusRequester, menuFocusRequester = menuFocusRequester, onMenuFocusChanged = { focused ->
                if (focused) menuHasFocus = true
            }, onChannelFocusChanged = { focused ->
                if (focused) menuHasFocus = false
            }, onReportIssueClick = {
                reportStatus = null
                reportSent = false
                showReportDialog = true
            }, onToggleFavorite = onToggleFavorite, onChannelClick = { selectedChannel ->
                onChannelClick(selectedChannel)
                showChannelList = false
            }, onLongPress = { selectedChannel ->
                longPressedChannel = selectedChannel
            })
        }
    }
    longPressedChannel?.let { selectedChannel ->
        ChannelActionMenu(channel = selectedChannel, isFavorite = selectedChannel.id in favoriteIds, onToggleFavorite = { onToggleFavoriteFor(selectedChannel) }, onHideChannel = { onHideChannel(selectedChannel) }, onDismiss = { longPressedChannel = null })
    }
    if (showReportDialog) {
        DiagnosticReportDialog(
            channelName = channel.name,
            isSubmitting = isSubmittingReport,
            status = reportStatus,
            isSent = reportSent,
            onDismiss = { showReportDialog = false },
            onSubmit = { category ->
                scope.launch {
                    isSubmittingReport = true
                    reportStatus = null
                    try {
                        val result = onReportIssue(category, activeSource?.sourceKey ?: channel.sourceKey)
                        reportSent = result.success
                        reportStatus = if (result.success) {
                            "Laporan berhasil dikirim. Terima kasih."
                        } else {
                            "Gagal mengirim laporan (${result.code}). Periksa koneksi atau login DigiTV Lab."
                        }
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        reportSent = false
                        reportStatus = "Laporan gagal dikirim. Coba lagi."
                    } finally {
                        isSubmittingReport = false
                    }
                }
            }
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun ChannelBottomPanel(
    channel: Channel,
    allChannels: List<Channel>,
    currentIndex: Int,
    epgClockTick: Int,
    isFavorite: Boolean,
    favoriteIds: List<String>,
    listState: LazyListState,
    canReportIssue: Boolean,
    channelFocusRequester: FocusRequester,
    menuFocusRequester: FocusRequester,
    onMenuFocusChanged: (Boolean) -> Unit,
    onChannelFocusChanged: (Boolean) -> Unit,
    onReportIssueClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onChannelClick: (Channel) -> Unit,
    onLongPress: (Channel) -> Unit
) {
    val panelNowNext = remember(channel.tvgId, epgClockTick) { EpgRepository.nowNext(channel.tvgId) }
    val reportFocusRequester = if (canReportIssue) menuFocusRequester else remember { FocusRequester() }
    val favoriteFocusRequester = remember { FocusRequester() }
    val channelMenuFocusRequester = if (canReportIssue) reportFocusRequester else favoriteFocusRequester
    Column(modifier = Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f), AppColors.Background.copy(alpha = 0.98f)))).padding(start = 48.dp, end = 48.dp, top = 62.dp, bottom = 30.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)).background(AppColors.Primary), contentAlignment = Alignment.Center) {
                Text(text = "${currentIndex + 1}", color = Color.White, style = MaterialTheme.typography.titleMedium)
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = channel.name, color = AppColors.TextPrimary, style = MaterialTheme.typography.headlineSmall, maxLines = 1)
                    if (channel.isLive) {
                        Spacer(modifier = Modifier.width(10.dp))
                        LiveBadge()
                    }
                }
                if (channel.group.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = channel.group.replace(";", " • "), color = AppColors.TextSecondary, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
                panelNowNext.now?.let {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(AppColors.Primary))
                        Spacer(modifier = Modifier.width(7.dp))
                        Text(text = it.title, color = AppColors.TextPrimary, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                    }
                }
                panelNowNext.next?.let {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(text = "Berikutnya • ${it.title}", color = AppColors.TextMuted, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                }
                if (panelNowNext.now == null && panelNowNext.next == null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(text = "Informasi program tidak tersedia", color = AppColors.TextMuted, style = MaterialTheme.typography.bodySmall)
                }
            }
            Spacer(modifier = Modifier.width(24.dp))
            if (canReportIssue) {
                ReportIssueButton(
                    focusRequester = reportFocusRequester,
                    channelFocusRequester = channelFocusRequester,
                    onFocusChanged = onMenuFocusChanged,
                    onClick = onReportIssueClick
                )
                Spacer(modifier = Modifier.width(12.dp))
            }
            FavoriteButton(
                isFavorite = isFavorite,
                focusRequester = favoriteFocusRequester,
                channelFocusRequester = channelFocusRequester,
                onFocusChanged = onMenuFocusChanged,
                onClick = onToggleFavorite
            )
        }
        Spacer(modifier = Modifier.height(22.dp))
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(text = "Channel", color = AppColors.TextPrimary, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = "${allChannels.size}", color = AppColors.TextMuted, style = MaterialTheme.typography.labelMedium)
            Spacer(modifier = Modifier.weight(1f))
            Text(text = "← → Pilih", color = AppColors.TextMuted, style = MaterialTheme.typography.labelSmall)
        }
        Spacer(modifier = Modifier.height(12.dp))
        LazyRow(state = listState, contentPadding = PaddingValues(horizontal = 2.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            itemsIndexed(items = allChannels, key = { _, item -> item.id }) { index, item ->
                val itemFocusRequester = remember { FocusRequester() }
                var isOnline by remember(item.id) { mutableStateOf<Boolean?>(null) }
                LaunchedEffect(item.streamUrl) {
                    delay(400)
                    isOnline = StreamChecker.isAvailable(item.streamUrl)
                }
                val nowTitle = remember(item.tvgId, epgClockTick) { EpgRepository.nowNext(item.tvgId).now?.title }
                ModernPlayerChannelCard(channel = item, isOnline = isOnline, nowTitle = nowTitle, isFavorite = item.id in favoriteIds, isCurrent = item.id == channel.id, focusRequester = if (index == currentIndex) channelFocusRequester else itemFocusRequester, upFocusRequester = channelMenuFocusRequester, onFocusChanged = onChannelFocusChanged, onClick = { onChannelClick(item) }, onLongPress = { onLongPress(item) })
            }
        }
    }
}

@Composable
private fun ReportIssueButton(
    focusRequester: FocusRequester,
    channelFocusRequester: FocusRequester,
    onFocusChanged: (Boolean) -> Unit,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (focused) AppColors.SurfaceFocus else AppColors.SurfaceElevated)
            .border(
                width = if (focused) 2.dp else 0.dp,
                color = if (focused) Color.White else Color.Transparent,
                shape = RoundedCornerShape(12.dp)
            )
            .focusRequester(focusRequester)
            .focusProperties { down = channelFocusRequester }
            .onFocusChanged {
                focused = it.isFocused
                onFocusChanged(it.isFocused)
            }
            .clickable(onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = "!", color = AppColors.TextSecondary, style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.width(7.dp))
        Text(text = "Laporkan masalah", color = AppColors.TextPrimary, style = MaterialTheme.typography.labelLarge)
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun DiagnosticReportDialog(
    channelName: String,
    isSubmitting: Boolean,
    status: String?,
    isSent: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    val firstOptionFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(100)
        firstOptionFocusRequester.requestFocus()
    }
    Dialog(onDismissRequest = { if (!isSubmitting) onDismiss() }) {
        Column(
            modifier = Modifier
                .widthIn(min = 420.dp, max = 560.dp)
                .background(AppColors.Surface, RoundedCornerShape(20.dp))
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Laporkan masalah channel",
                color = AppColors.TextPrimary,
                style = MaterialTheme.typography.headlineSmall
            )
            Text(text = channelName, color = AppColors.TextSecondary, style = MaterialTheme.typography.bodyMedium)
            if (isSubmitting) {
                Text(
                    text = "Mengirim laporan...",
                    color = AppColors.TextSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
            } else if (status != null) {
                Text(
                    text = status,
                    color = if (isSent) AppColors.OnlineGreen else AppColors.TextSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                Text(text = "Pilih jenis masalah:", color = AppColors.TextSecondary, style = MaterialTheme.typography.bodyMedium)
            }
            if (!isSent) {
                androidx.tv.material3.Button(
                    onClick = { onSubmit("player") },
                    enabled = !isSubmitting,
                    modifier = Modifier.focusRequester(firstOptionFocusRequester)
                ) { Text("Tidak bisa diputar") }
                androidx.tv.material3.Button(
                    onClick = { onSubmit("source") },
                    enabled = !isSubmitting
                ) { Text("Stream bermasalah") }
                androidx.tv.material3.Button(
                    onClick = { onSubmit("network") },
                    enabled = !isSubmitting
                ) { Text("Masalah jaringan") }
            }
            androidx.tv.material3.Button(
                onClick = onDismiss,
                enabled = !isSubmitting
            ) { Text(if (isSent) "Selesai" else "Batal") }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun ModernPlayerChannelCard(
    channel: Channel,
    isOnline: Boolean?,
    nowTitle: String?,
    isFavorite: Boolean,
    isCurrent: Boolean,
    focusRequester: FocusRequester,
    upFocusRequester: FocusRequester,
    onFocusChanged: (Boolean) -> Unit,
    onClick: () -> Unit,
    onLongPress: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Box(modifier = Modifier.width(190.dp).height(118.dp).focusProperties { up = upFocusRequester }.focusRequester(focusRequester).onFocusChanged {
        focused = it.isFocused
        onFocusChanged(it.isFocused)
    }.clip(RoundedCornerShape(14.dp)).background(when { focused -> AppColors.SurfaceFocus; isCurrent -> AppColors.SurfaceElevated; else -> AppColors.Background }).border(width = when { focused -> 3.dp; isCurrent -> 2.dp; else -> 0.dp }, color = when { focused -> Color.White; isCurrent -> AppColors.Primary; else -> Color.Transparent }, shape = RoundedCornerShape(14.dp)).clickable(onClick = onClick)) {
        Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(34.dp).clip(RoundedCornerShape(9.dp)).background(AppColors.Primary), contentAlignment = Alignment.Center) {
                    Text(text = "TV", color = Color.White, style = MaterialTheme.typography.labelSmall)
                }
                Spacer(modifier = Modifier.width(9.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = channel.name, color = AppColors.TextPrimary, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        when (isOnline) {
                            true -> {
                                Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(AppColors.OnlineGreen))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(text = "Online", color = AppColors.TextSecondary, style = MaterialTheme.typography.labelSmall)
                            }
                            false -> Text(text = "Offline", color = AppColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                            null -> Text(text = "Checking...", color = AppColors.TextMuted, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                if (isFavorite) Text(text = "★", color = AppColors.FavoriteYellow, style = MaterialTheme.typography.labelMedium)
            }
            Spacer(modifier = Modifier.weight(1f))
            Text(text = nowTitle ?: if (isCurrent) "Sedang diputar" else "Tidak ada EPG", color = if (focused) AppColors.TextPrimary else AppColors.TextSecondary, style = MaterialTheme.typography.labelSmall, maxLines = 1)
            if (isCurrent) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.width(24.dp).height(3.dp).clip(RoundedCornerShape(10.dp)).background(AppColors.Primary))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "NOW PLAYING", color = AppColors.Primary, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun LiveBadge() {
    Row(modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(AppColors.LiveRed.copy(alpha = 0.14f)).padding(horizontal = 7.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(AppColors.LiveRed))
        Spacer(modifier = Modifier.width(5.dp))
        Text(text = "LIVE", color = AppColors.LiveRed, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun FavoriteButton(
    isFavorite: Boolean,
    focusRequester: FocusRequester,
    channelFocusRequester: FocusRequester,
    onFocusChanged: (Boolean) -> Unit,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Row(modifier = Modifier
        .clip(RoundedCornerShape(12.dp))
        .background(if (focused) AppColors.SurfaceFocus else AppColors.SurfaceElevated)
        .border(width = if (focused) 2.dp else 0.dp, color = if (focused) Color.White else Color.Transparent, shape = RoundedCornerShape(12.dp))
        .focusRequester(focusRequester)
        .focusProperties { down = channelFocusRequester }
        .onFocusChanged {
            focused = it.isFocused
            onFocusChanged(it.isFocused)
        }
        .clickable(onClick = onClick)
        .padding(horizontal = 15.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text = if (isFavorite) "★" else "☆", color = if (isFavorite) AppColors.FavoriteYellow else AppColors.TextSecondary, style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.width(7.dp))
        Text(text = if (isFavorite) "Favorit" else "Favoritkan", color = AppColors.TextPrimary, style = MaterialTheme.typography.labelLarge)
    }
}
@Composable
private fun ChannelInfoBanner(
    number: Int,
    name: String,
    nowTitle: String?,
    numberEntry: String
) {
    val shape = RoundedCornerShape(bottomEnd = 16.dp)
    Column(
        modifier = Modifier
            .padding(start = 28.dp, top = 28.dp)
            .widthIn(max = 420.dp)
            .clip(shape)
            .background(Color.Black.copy(alpha = 0.72f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), shape)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (numberEntry.isNotEmpty()) numberEntry else number.toString(),
                color = AppColors.Primary,
                style = MaterialTheme.typography.headlineSmall
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = name,
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1
            )
        }
        if (!nowTitle.isNullOrBlank() && numberEntry.isEmpty()) {
            Text(
                text = nowTitle,
                color = Color.White.copy(alpha = 0.75f),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1
            )
        } else if (numberEntry.isNotEmpty()) {
            Text(
                text = "Pilih channel…",
                color = Color.White.copy(alpha = 0.55f),
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

/** KEYCODE_0..9 dan KEYCODE_NUMPAD_0..9 → digit, selain itu null. */
private fun Int.toDigitCharOrNull(): Char? = when (this) {
    AndroidKeyEvent.KEYCODE_0, AndroidKeyEvent.KEYCODE_NUMPAD_0 -> '0'
    AndroidKeyEvent.KEYCODE_1, AndroidKeyEvent.KEYCODE_NUMPAD_1 -> '1'
    AndroidKeyEvent.KEYCODE_2, AndroidKeyEvent.KEYCODE_NUMPAD_2 -> '2'
    AndroidKeyEvent.KEYCODE_3, AndroidKeyEvent.KEYCODE_NUMPAD_3 -> '3'
    AndroidKeyEvent.KEYCODE_4, AndroidKeyEvent.KEYCODE_NUMPAD_4 -> '4'
    AndroidKeyEvent.KEYCODE_5, AndroidKeyEvent.KEYCODE_NUMPAD_5 -> '5'
    AndroidKeyEvent.KEYCODE_6, AndroidKeyEvent.KEYCODE_NUMPAD_6 -> '6'
    AndroidKeyEvent.KEYCODE_7, AndroidKeyEvent.KEYCODE_NUMPAD_7 -> '7'
    AndroidKeyEvent.KEYCODE_8, AndroidKeyEvent.KEYCODE_NUMPAD_8 -> '8'
    AndroidKeyEvent.KEYCODE_9, AndroidKeyEvent.KEYCODE_NUMPAD_9 -> '9'
    else -> null
}

private fun Int.floorMod(m: Int): Int {
    val r = this % m
    return if (r < 0) r + m else r
}
