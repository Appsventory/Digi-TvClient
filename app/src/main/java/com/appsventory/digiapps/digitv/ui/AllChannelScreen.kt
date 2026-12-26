package com.appsventory.digiapps.digitv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.appsventory.digiapps.digitv.Channel
import com.appsventory.digiapps.digitv.R
import com.appsventory.digiapps.digitv.data.EpgRepository
import com.appsventory.digiapps.digitv.data.StreamChecker
import com.appsventory.digiapps.digitv.ui.components.ChannelActionMenu
import com.appsventory.digiapps.digitv.ui.components.ChannelCard
import com.appsventory.digiapps.digitv.ui.components.focusRing
import com.appsventory.digiapps.digitv.ui.theme.AppColors
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun AllChannelScreen(
    channels: List<Channel>,
    epgClockTick: Int = 0,
    favoriteIds: List<String> = emptyList(),
    onToggleFavorite: (Channel) -> Unit = {},
    onHideChannel: (Channel) -> Unit = {},
    onChannelClick: (Channel) -> Unit,
    onBack: () -> Unit
) {
    var longPressedChannel by remember { mutableStateOf<Channel?>(null) }
    // True cuma kalau tombol yang tadi ditahan buat munculin popup ini udah
    // BENERAN dilepas (sinyal asli dari ChannelCard, bukan delay tebakan).
    var menuReadyToFocus by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Semua") }
    var isSearchOpen by remember { mutableStateOf(false) }
    var debouncedQuery by remember { mutableStateOf("") }
    val keyboardController = LocalSoftwareKeyboardController.current
    val searchButtonFocusRequester = remember { FocusRequester() }
    val searchFieldFocusRequester = remember { FocusRequester() }
    val categoryFocusRequester = remember { FocusRequester() }
    val firstChannelFocusRequester = remember { FocusRequester() }
    var currentTime by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        while (true) {
            currentTime = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
            delay(1000)
        }
    }
    val categories = remember(channels) {
        val groups = channels.flatMap { channel -> channel.group.split(";").map { it.trim() }.filter { it.isNotEmpty() } }.distinct().sorted()
        listOf("Semua", "★ Favorit") + groups
    }
    LaunchedEffect(categories) {
        if (selectedCategory !in categories) selectedCategory = "Semua"
    }
    LaunchedEffect(searchQuery) {
        delay(250)
        debouncedQuery = searchQuery
    }
    val filteredChannels = remember(channels, debouncedQuery, selectedCategory, favoriteIds) {
        channels.filter { channel ->
            val matchSearch = debouncedQuery.isBlank() || channel.name.contains(debouncedQuery, ignoreCase = true)
            val channelGroups = channel.group.split(";").map { it.trim() }.filter { it.isNotEmpty() }
            val matchCategory = selectedCategory == "Semua" || (selectedCategory == "★ Favorit" && channel.id in favoriteIds) || selectedCategory in channelGroups
            matchSearch && matchCategory
        }
    }
    BackHandler {
        if (isSearchOpen) {
            isSearchOpen = false
            searchQuery = ""
            keyboardController?.hide()
        } else onBack()
    }
    LaunchedEffect(isSearchOpen) {
        if (isSearchOpen) {
            delay(100)
            searchFieldFocusRequester.requestFocus()
        }
    }
    Box(modifier = Modifier.fillMaxSize().background(AppColors.Background)) {
        Column(modifier = Modifier.fillMaxSize().padding(start = 52.dp, end = 52.dp, top = 28.dp, bottom = 28.dp)) {
            Row(modifier = Modifier.fillMaxWidth().height(54.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = "Semua Channel", color = AppColors.TextPrimary, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.width(12.dp))
                    Box(modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(AppColors.SurfaceElevated).padding(horizontal = 9.dp, vertical = 5.dp)) {
                        Text(text = "${filteredChannels.size} channel", color = AppColors.TextSecondary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium)
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                if (isSearchOpen) {
                    SearchInput(query = searchQuery, focusRequester = searchFieldFocusRequester, downFocusRequester = categoryFocusRequester, onQueryChange = { searchQuery = it }, onClose = {
                        searchQuery = ""
                        isSearchOpen = false
                        keyboardController?.hide()
                    })
                } else {
                    SearchButton(focusRequester = searchButtonFocusRequester, downFocusRequester = categoryFocusRequester, onClick = { isSearchOpen = true })
                }
                Spacer(modifier = Modifier.width(16.dp))
                Text(text = currentTime, color = AppColors.TextPrimary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            Spacer(modifier = Modifier.height(18.dp))
            CategoryRow(categories = categories, selectedCategory = selectedCategory, categoryFocusRequester = categoryFocusRequester, firstChannelFocusRequester = firstChannelFocusRequester, onCategorySelected = { selectedCategory = it })
            Spacer(modifier = Modifier.height(18.dp))
            if (filteredChannels.isEmpty()) {
                EmptyChannelState(hasSearch = searchQuery.isNotBlank(), hasCategory = selectedCategory != "Semua")
            } else {
                LazyVerticalGrid(columns = GridCells.Fixed(5), verticalArrangement = Arrangement.spacedBy(14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 24.dp)) {
                    items(items = filteredChannels, key = { it.id }) { channel ->
                        var isOnline by remember(channel.id) { mutableStateOf<Boolean?>(null) }
                        LaunchedEffect(channel.streamUrl) {
                            delay(400)
                            isOnline = StreamChecker.isAvailable(channel.streamUrl)
                        }
                        val nowTitle = remember(channel.tvgId, epgClockTick) { EpgRepository.nowNext(channel.tvgId).now?.title }
                        ChannelCard(channel = channel, isOnline = isOnline, nowTitle = nowTitle, isFavorite = channel.id in favoriteIds, onClick = { onChannelClick(channel) }, onLongPress = { menuReadyToFocus = false; longPressedChannel = channel }, onLongPressKeyReleased = { menuReadyToFocus = true }, modifier = Modifier.fillMaxWidth().then(if (channel.id == filteredChannels.firstOrNull()?.id) Modifier.focusRequester(firstChannelFocusRequester).focusProperties { up = categoryFocusRequester } else Modifier))
                    }
                }
            }
        }
        longPressedChannel?.let { channel ->
            ChannelActionMenu(channel = channel, isFavorite = channel.id in favoriteIds, readyToFocus = menuReadyToFocus, onToggleFavorite = { onToggleFavorite(channel) }, onHideChannel = { onHideChannel(channel) }, onDismiss = { longPressedChannel = null })
        }
    }
}

@Composable
private fun SearchIcon(tint: Color, size: androidx.compose.ui.unit.Dp = 22.dp) {
    Image(
        painter = painterResource(R.drawable.ic_search),
        contentDescription = "Cari",
        modifier = Modifier.size(size),
        colorFilter = ColorFilter.tint(tint)
    )
}

@Composable
private fun SearchButton(focusRequester: FocusRequester, downFocusRequester: FocusRequester, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(modifier = Modifier.size(48.dp).focusProperties { down = downFocusRequester }.focusRequester(focusRequester).clip(RoundedCornerShape(12.dp)).background(if (focused) AppColors.SurfaceFocus else AppColors.Surface).border(width = if (focused) 3.dp else 0.dp, color = if (focused) AppColors.FocusRingOnAccent else Color.Transparent, shape = RoundedCornerShape(12.dp)).onFocusChanged { focused = it.isFocused }.clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        SearchIcon(tint = if (focused) AppColors.TextPrimary else AppColors.TextSecondary, size = 24.dp)
    }
}

@Composable
private fun SearchInput(query: String, focusRequester: FocusRequester, downFocusRequester: FocusRequester, onQueryChange: (String) -> Unit, onClose: () -> Unit) {
    Row(modifier = Modifier.width(330.dp).height(48.dp).focusProperties { down = downFocusRequester }.clip(RoundedCornerShape(12.dp)).background(AppColors.SurfaceElevated).border(width = 2.dp, color = AppColors.Primary, shape = RoundedCornerShape(12.dp)).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        SearchIcon(tint = AppColors.Primary, size = 20.dp)
        Spacer(modifier = Modifier.width(10.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(text = "Cari channel...", color = AppColors.TextMuted, style = MaterialTheme.typography.bodyMedium)
            }
            BasicTextField(value = query, onValueChange = onQueryChange, modifier = Modifier.fillMaxWidth().focusRequester(focusRequester).focusProperties { down = downFocusRequester }, textStyle = MaterialTheme.typography.bodyMedium.copy(color = AppColors.TextPrimary), singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { onClose() }))
        }
        if (query.isNotEmpty()) {
            Text(text = "×", color = AppColors.TextSecondary, style = MaterialTheme.typography.titleMedium, modifier = Modifier.clickable { onQueryChange("") }.padding(6.dp))
        }
    }
}

@Composable
private fun CategoryRow(categories: List<String>, selectedCategory: String, categoryFocusRequester: FocusRequester, firstChannelFocusRequester: FocusRequester, onCategorySelected: (String) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        itemsIndexed(categories, key = { _, category -> category }) { _, category ->
            val selected = category == selectedCategory
            Box(modifier = Modifier.then(if (selected) Modifier.focusRequester(categoryFocusRequester) else Modifier).focusProperties { down = firstChannelFocusRequester }.clip(RoundedCornerShape(10.dp)).background(if (selected) AppColors.Primary else AppColors.Surface).focusRing(RoundedCornerShape(10.dp), color = AppColors.FocusRingOnAccent).clickable { onCategorySelected(category) }.padding(horizontal = 15.dp, vertical = 8.dp)) {
                Text(text = category, color = AppColors.TextPrimary, style = MaterialTheme.typography.labelLarge, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun EmptyChannelState(hasSearch: Boolean, hasCategory: Boolean) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(modifier = Modifier.size(64.dp).clip(RoundedCornerShape(18.dp)).background(AppColors.Surface), contentAlignment = Alignment.Center) {
                SearchIcon(tint = AppColors.TextSecondary, size = 28.dp)
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(text = "Channel tidak ditemukan", color = AppColors.TextPrimary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(5.dp))
            Text(text = when { hasSearch -> "Coba gunakan kata kunci lain."; hasCategory -> "Coba pilih kategori lain."; else -> "Belum ada channel yang tersedia." }, color = AppColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
        }
    }
}