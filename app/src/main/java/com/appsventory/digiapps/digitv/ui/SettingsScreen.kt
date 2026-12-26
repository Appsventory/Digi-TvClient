package com.appsventory.digiapps.digitv.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.LocalTextStyle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.appsventory.digiapps.digitv.data.BufferDelayRange
import com.appsventory.digiapps.digitv.data.SourceMode
import com.appsventory.digiapps.digitv.data.VideoQuality
import com.appsventory.digiapps.digitv.data.db.HiddenChannelEntity
import com.appsventory.digiapps.digitv.data.db.SavedUrlEntity
import com.appsventory.digiapps.digitv.ui.components.focusRing
import com.appsventory.digiapps.digitv.ui.theme.AccentTheme
import com.appsventory.digiapps.digitv.ui.theme.AppColors
import kotlinx.coroutines.delay

private val PageH = 48.dp
private val MaxContent = 920.dp
private val R = 12.dp

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun SettingsScreen(
    currentUrl: String,
    currentEpgUrl: String = "",
    savedPlaylistUrls: List<SavedUrlEntity> = emptyList(),
    savedEpgUrls: List<SavedUrlEntity> = emptyList(),
    currentQuality: VideoQuality = VideoQuality.DEFAULT,
    currentBufferDelaySeconds: Int = BufferDelayRange.DEFAULT_SECONDS,
    currentAccent: AccentTheme = AccentTheme.DEFAULT,
    hiddenChannels: List<HiddenChannelEntity> = emptyList(),
    currentSourceMode: SourceMode = SourceMode.EXTERNAL,
    currentApiOrigin: String = "",
    currentDigiUsername: String = "",
    isInternalLoggedIn: Boolean = false,
    accountStatusText: String = "",
    /** Indikator kesehatan polling, mis. "Terhubung · dicek 12 dtk lalu". Kosong = sembunyikan. */
    connectionHealthText: String = "",
    currentAnimationsEnabled: Boolean = true,
    onSourceModeChange: (SourceMode) -> Unit = {},
    onSaveApiOrigin: (String) -> Unit = {},
    onSaveDigiUsername: (String) -> Unit = {},
    onInternalLogin: (origin: String, username: String, password: String) -> Unit = { _, _, _ -> },
    onInternalRefresh: () -> Unit = {},
    onInternalLogout: () -> Unit = {},
    onUnhideChannel: (HiddenChannelEntity) -> Unit = {},
    onSaveUrl: (String) -> Unit,
    onSaveLocalFile: (Uri) -> Unit,
    onSaveEpgUrl: (String) -> Unit = {},
    onDeleteSavedPlaylist: (SavedUrlEntity) -> Unit = {},
    onDeleteSavedEpg: (SavedUrlEntity) -> Unit = {},
    onQualityChange: (VideoQuality) -> Unit = {},
    onBufferDelayChange: (Int) -> Unit = {},
    onAccentChange: (AccentTheme) -> Unit = {},
    onAnimationsEnabledChange: (Boolean) -> Unit = {},
    onBack: () -> Unit
) {
    var urlText by remember { mutableStateOf(currentUrl) }
    var epgUrlText by remember { mutableStateOf(currentEpgUrl) }
    var apiOriginText by remember { mutableStateOf(currentApiOrigin) }
    var digiUsernameText by remember { mutableStateOf(currentDigiUsername) }
    var digiPasswordText by remember { mutableStateOf("") }
    val backFocus = remember { FocusRequester() }

    BackHandler { onBack() }
    LaunchedEffect(Unit) {
        delay(200)
        backFocus.requestFocus()
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let { onSaveLocalFile(it) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.Background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = MaxContent)
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState())
                .padding(start = PageH, end = PageH, top = 28.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Pengaturan",
                        style = MaterialTheme.typography.headlineMedium,
                        color = AppColors.TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Sumber · pemutaran · tampilan",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppColors.TextMuted
                    )
                }
                PillButton(
                    text = "Kembali",
                    focusRequester = backFocus,
                    primary = false,
                    onClick = onBack
                )
            }

            // Mode switch — full width segmented
            SettingsBlock(label = "Sumber channel") {
                SegmentedTwo(
                    left = "External",
                    right = "Internal",
                    leftSelected = currentSourceMode == SourceMode.EXTERNAL,
                    onLeft = { onSourceModeChange(SourceMode.EXTERNAL) },
                    onRight = { onSourceModeChange(SourceMode.INTERNAL) }
                )
                Text(
                    text = if (currentSourceMode == SourceMode.EXTERNAL)
                        "Playlist M3U dari URL atau file lokal."
                    else
                        "Login akun DigiTV Lab (origin + kredensial).",
                    color = AppColors.TextMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            if (currentSourceMode == SourceMode.EXTERNAL) {
                SettingsBlock(label = "Playlist") {
                    Field(
                        label = "URL M3U / M3U8",
                        value = urlText,
                        onValueChange = { urlText = it },
                        placeholder = "https://example.com/playlist.m3u"
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PillButton("Simpan & muat", primary = true) { onSaveUrl(urlText) }
                        PillButton("Pilih file", primary = false) {
                            filePicker.launch(arrayOf("audio/*", "text/*", "*/*"))
                        }
                    }
                    if (savedPlaylistUrls.isNotEmpty()) {
                        MetaLabel("Tersimpan")
                        ChipRow(
                            items = savedPlaylistUrls,
                            labelOf = { it.label.ifBlank { shortUrl(it.url) } },
                            onPick = {
                                urlText = it.url
                                onSaveUrl(it.url)
                            },
                            onDelete = onDeleteSavedPlaylist
                        )
                    }
                }

                SettingsBlock(label = "EPG") {
                    Field(
                        label = "URL XMLTV",
                        value = epgUrlText,
                        onValueChange = { epgUrlText = it },
                        placeholder = "https://example.com/epg.xml"
                    )
                    PillButton("Simpan EPG", primary = true) { onSaveEpgUrl(epgUrlText) }
                    if (savedEpgUrls.isNotEmpty()) {
                        MetaLabel("Tersimpan")
                        ChipRow(
                            items = savedEpgUrls,
                            labelOf = { it.label.ifBlank { shortUrl(it.url) } },
                            onPick = {
                                epgUrlText = it.url
                                onSaveEpgUrl(it.url)
                            },
                            onDelete = onDeleteSavedEpg
                        )
                    }
                    Text(
                        text = "Format .xml / .xml.gz",
                        color = AppColors.TextMuted,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            if (currentSourceMode == SourceMode.INTERNAL) {
                SettingsBlock(label = "Akun DigiTV Lab") {
                    Field(
                        label = "API origin",
                        value = apiOriginText,
                        onValueChange = { apiOriginText = it },
                        placeholder = "https://tv.example.com"
                    )
                    Field(
                        label = "Email / username",
                        value = digiUsernameText,
                        onValueChange = { digiUsernameText = it },
                        placeholder = "pengguna@example.com"
                    )
                    Field(
                        label = "Password",
                        value = digiPasswordText,
                        onValueChange = { digiPasswordText = it },
                        placeholder = "••••••••"
                    )
                    if (accountStatusText.isNotBlank()) {
                        StatusLine(text = accountStatusText)
                    }
                    if (connectionHealthText.isNotBlank()) {
                        StatusLine(text = connectionHealthText)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (isInternalLoggedIn) {
                            PillButton("Logout", primary = false, onClick = onInternalLogout)
                            PillButton("Muat ulang katalog", primary = true, onClick = onInternalRefresh)
                        } else {
                            PillButton("Login / checkout", primary = true) {
                                onSaveApiOrigin(apiOriginText)
                                onSaveDigiUsername(digiUsernameText)
                                onInternalLogin(apiOriginText, digiUsernameText, digiPasswordText)
                            }
                        }
                    }
                    Text(
                        text = "Origin = scheme + host saja, tanpa path /api/v1.",
                        color = AppColors.TextMuted,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            SettingsBlock(label = "Pemutaran") {
                MetaLabel("Kualitas video")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VideoQuality.entries.forEach { q ->
                        SelectChip(
                            label = q.label,
                            selected = q == currentQuality,
                            onClick = { onQualityChange(q) }
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                MetaLabel("Buffer live")
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Stepper("−", enabled = currentBufferDelaySeconds > BufferDelayRange.MIN_SECONDS) {
                        onBufferDelayChange(
                            (currentBufferDelaySeconds - 1).coerceAtLeast(BufferDelayRange.MIN_SECONDS)
                        )
                    }
                    Text(
                        text = "${currentBufferDelaySeconds}s",
                        color = AppColors.TextPrimary,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.width(52.dp)
                    )
                    Stepper("+", enabled = currentBufferDelaySeconds < BufferDelayRange.MAX_SECONDS) {
                        onBufferDelayChange(
                            (currentBufferDelaySeconds + 1).coerceAtMost(BufferDelayRange.MAX_SECONDS)
                        )
                    }
                    Text(
                        text = "Lebih besar = lebih stabil, delay naik",
                        color = AppColors.TextMuted,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            SettingsBlock(label = "Tampilan") {
                MetaLabel("Warna aksen")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AccentTheme.entries.toList()) { theme ->
                        AccentChip(
                            theme = theme,
                            selected = theme == currentAccent,
                            onClick = { onAccentChange(theme) }
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                MetaLabel("Animasi status")
                SegmentedTwo(
                    left = "Aktif",
                    right = "Nonaktif",
                    leftSelected = currentAnimationsEnabled,
                    onLeft = { onAnimationsEnabledChange(true) },
                    onRight = { onAnimationsEnabledChange(false) }
                )
                Text(
                    text = "Nonaktifkan di TV box murah jika awan/Digi patah-patah.",
                    color = AppColors.TextMuted,
                    style = MaterialTheme.typography.labelMedium
                )
            }

            if (hiddenChannels.isNotEmpty()) {
                SettingsBlock(label = "Channel tersembunyi · ${hiddenChannels.size}") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        hiddenChannels.forEach { hidden ->
                            HiddenRow(channel = hidden, onUnhide = { onUnhideChannel(hidden) })
                        }
                    }
                }
            }
        }
    }
}

private fun shortUrl(url: String): String {
    val s = url.substringAfter("://")
    return s.take(28) + if (s.length > 28) "…" else ""
}

@Composable
private fun SettingsBlock(
    label: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(R))
            .background(AppColors.Surface)
            .border(1.dp, AppColors.BorderSubtle, RoundedCornerShape(R))
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = label.uppercase(),
            color = AppColors.TextMuted,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium
        )
        content()
    }
}

@Composable
private fun MetaLabel(text: String) {
    Text(
        text = text,
        color = AppColors.TextSecondary,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Medium
    )
}

@Composable
private fun StatusLine(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(AppColors.Background)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(AppColors.Primary)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = text,
            color = AppColors.TextSecondary,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun SegmentedTwo(
    left: String,
    right: String,
    leftSelected: Boolean,
    onLeft: () -> Unit,
    onRight: () -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(AppColors.Background)
            .border(1.dp, AppColors.BorderSubtle, shape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        SegmentPart(left, leftSelected, Modifier.weight(1f), onLeft)
        SegmentPart(right, !leftSelected, Modifier.weight(1f), onRight)
    }
}

@Composable
private fun SegmentPart(
    label: String,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                when {
                    selected -> AppColors.Primary
                    focused -> AppColors.SurfaceFocus
                    else -> Color.Transparent
                }
            )
            .border(
                width = if (focused && !selected) 2.dp else 0.dp,
                color = if (focused && !selected) Color.White else Color.Transparent,
                shape = shape
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = when {
                selected -> Color.White
                focused -> AppColors.TextPrimary
                else -> AppColors.TextSecondary
            },
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}

@Composable
private fun PillButton(
    text: String,
    primary: Boolean,
    focusRequester: FocusRequester? = null,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .clip(shape)
            .background(
                when {
                    primary && focused -> Color.White
                    primary -> AppColors.Primary
                    focused -> AppColors.SurfaceFocus
                    else -> AppColors.SurfaceElevated
                }
            )
            .border(
                width = if (focused && !primary) 2.dp else 0.dp,
                color = if (focused && !primary) Color.White else Color.Transparent,
                shape = shape
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp)
    ) {
        Text(
            text = text,
            color = when {
                primary && focused -> Color.Black
                primary -> Color.White
                else -> AppColors.TextPrimary
            },
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun Field(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String
) {
    var isEditing by remember { mutableStateOf(false) }
    var hasGainedFocus by remember { mutableStateOf(false) }
    var isBoxFocused by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val shape = RoundedCornerShape(10.dp)

    LaunchedEffect(isEditing) {
        if (isEditing) focusRequester.requestFocus()
        else {
            hasGainedFocus = false
            keyboardController?.hide()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            color = AppColors.TextSecondary,
            style = MaterialTheme.typography.labelMedium
        )
        if (!isEditing) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(if (isBoxFocused) AppColors.SurfaceFocus else AppColors.Background)
                    .border(
                        width = if (isBoxFocused) 2.dp else 1.dp,
                        color = if (isBoxFocused) Color.White else AppColors.BorderSubtle,
                        shape = shape
                    )
                    .onFocusChanged { isBoxFocused = it.isFocused }
                    .clickable { isEditing = true }
                    .padding(horizontal = 14.dp, vertical = 13.dp)
            ) {
                Text(
                    text = value.ifEmpty { placeholder },
                    color = if (value.isEmpty()) AppColors.TextMuted else AppColors.TextPrimary,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(AppColors.Background)
                    .border(2.dp, AppColors.Primary, shape)
                    .padding(horizontal = 14.dp, vertical = 13.dp)
            ) {
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    textStyle = LocalTextStyle.current.copy(color = AppColors.TextPrimary),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { isEditing = false }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .onFocusChanged { state ->
                            if (state.isFocused) hasGainedFocus = true
                            else if (hasGainedFocus) isEditing = false
                        }
                )
            }
        }
    }
}

@Composable
private fun <T> ChipRow(
    items: List<T>,
    labelOf: (T) -> String,
    onPick: (T) -> Unit,
    onDelete: (T) -> Unit
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(items.size) { index ->
            val item = items[index]
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(AppColors.Background)
                    .border(1.dp, AppColors.BorderSubtle, RoundedCornerShape(8.dp))
            ) {
                Text(
                    text = labelOf(item),
                    color = AppColors.TextPrimary,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier
                        .focusRing(RoundedCornerShape(8.dp), color = Color.White)
                        .clickable { onPick(item) }
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                )
                Text(
                    text = "×",
                    color = AppColors.TextMuted,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier
                        .clip(CircleShape)
                        .focusRing(CircleShape, color = Color.White)
                        .clickable { onDelete(item) }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun SelectChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) AppColors.Primary else AppColors.Background)
            .border(
                width = 1.dp,
                color = if (selected) AppColors.Primary else AppColors.BorderSubtle,
                shape = shape
            )
            .focusRing(shape, color = Color.White)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else AppColors.TextPrimary,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}

@Composable
private fun AccentChip(theme: AccentTheme, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) theme.primary else AppColors.Background)
            .border(
                width = 1.dp,
                color = if (selected) theme.primary else AppColors.BorderSubtle,
                shape = shape
            )
            .focusRing(shape, color = if (selected) Color.White else theme.primary)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(if (selected) Color.White else theme.primary)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = theme.label,
                color = if (selected) Color.White else AppColors.TextPrimary,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            )
        }
    }
}

@Composable
private fun Stepper(text: String, enabled: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(shape)
            .background(if (enabled) AppColors.Background else AppColors.Surface)
            .border(1.dp, if (enabled) AppColors.BorderSubtle else Color.Transparent, shape)
            .focusRing(shape, color = Color.White)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (enabled) AppColors.TextPrimary else AppColors.TextMuted,
            style = MaterialTheme.typography.titleMedium
        )
    }
}

@Composable
private fun HiddenRow(channel: HiddenChannelEntity, onUnhide: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(AppColors.Background)
            .border(1.dp, AppColors.BorderSubtle, shape)
            .focusRing(shape, color = Color.White)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = channel.name.ifBlank { "Channel" },
            color = AppColors.TextPrimary,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(AppColors.Primary)
                .clickable(onClick = onUnhide)
                .padding(horizontal = 12.dp, vertical = 7.dp)
        ) {
            Text(
                text = "Tampilkan",
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
