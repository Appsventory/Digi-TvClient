package com.appsventory.digiapps.digitv

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.Display
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.appsventory.digiapps.digitv.data.ChannelCache
import com.appsventory.digiapps.digitv.data.BufferDelayRange
import com.appsventory.digiapps.digitv.data.EpgRepository
import com.appsventory.digiapps.digitv.data.M3uParser
import com.appsventory.digiapps.digitv.data.PlaylistPreferences
import com.appsventory.digiapps.digitv.data.SourceMode
import com.appsventory.digiapps.digitv.data.digitv.DigiTvRepository
import com.appsventory.digiapps.digitv.data.digitv.SecureCredentialsStore
import com.appsventory.digiapps.digitv.data.TvLauncherHelper
import com.appsventory.digiapps.digitv.data.VideoQuality
import com.appsventory.digiapps.digitv.data.db.AppDatabase
import com.appsventory.digiapps.digitv.data.db.FavoriteChannelEntity
import com.appsventory.digiapps.digitv.data.db.HiddenChannelEntity
import com.appsventory.digiapps.digitv.data.db.SavedUrlType
import com.appsventory.digiapps.digitv.ui.AllChannelScreen
import com.appsventory.digiapps.digitv.ui.HomeScreen
import com.appsventory.digiapps.digitv.ui.PlayerScreen
import com.appsventory.digiapps.digitv.ui.SettingsScreen
import com.appsventory.digiapps.digitv.ui.components.AccountStatusOverlay
import com.appsventory.digiapps.digitv.ui.components.CatalogEmptyOverlay
import com.appsventory.digiapps.digitv.ui.components.CatalogLoadingOverlay
import com.appsventory.digiapps.digitv.ui.components.accountStatusPresentation
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.appsventory.digiapps.digitv.data.digitv.SessionEvent
import com.appsventory.digiapps.digitv.ui.theme.AccentTheme
import com.appsventory.digiapps.digitv.ui.theme.AppColors
import com.appsventory.digiapps.digitv.ui.theme.DigiTVTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.BufferedReader
import java.io.InputStreamReader

sealed class Screen {
    object Home : Screen()
    object AllChannel : Screen()
    object Settings : Screen()
    data class Player(val channel: Channel) : Screen()
}

/**
 * Jembatan key remote → PlayerScreen. Compose onPreviewKeyEvent sering gagal di TV box
 * karena PlayerView/SurfaceView atau sistem mengonsumsi event sebelum sampai ke fokus Compose.
 * dispatchKeyEvent di Activity menangkap event lebih awal.
 */
object PlayerKeyBridge {
    @Volatile var active: Boolean = false
    /** true = event sudah diolah (jangan teruskan ke sistem). */
    @Volatile var handler: ((android.view.KeyEvent) -> Boolean)? = null
}

class MainActivity : ComponentActivity() {
    private var intentState = mutableStateOf<Intent?>(null)
    private var isPlayerScreenActive = false
    var onGlobalRemoteKey: ((android.view.KeyEvent) -> Boolean)? = null

    private fun processActivityKey(event: android.view.KeyEvent): Boolean {
        if (event.action == android.view.KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            Log.d("DigiTVKey", "${android.view.KeyEvent.keyCodeToString(event.keyCode)} (active=${PlayerKeyBridge.active})")
        }
        if (PlayerKeyBridge.active) {
            val handled = PlayerKeyBridge.handler?.invoke(event) == true
            if (handled) return true
        }
        val globalHandler = onGlobalRemoteKey
        if (globalHandler != null && globalHandler(event)) {
            return true
        }
        return false
    }

    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        if (processActivityKey(event)) return true
        return super.dispatchKeyEvent(event)
    }

    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent): Boolean {
        if (processActivityKey(event)) return true
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: android.view.KeyEvent): Boolean {
        if (processActivityKey(event)) return true
        return super.onKeyUp(keyCode, event)
    }

    override fun onKeyMultiple(keyCode: Int, repeatCount: Int, event: android.view.KeyEvent): Boolean {
        if (processActivityKey(event)) return true
        return super.onKeyMultiple(keyCode, repeatCount, event)
    }

    override fun onKeyShortcut(keyCode: Int, event: android.view.KeyEvent): Boolean {
        if (processActivityKey(event)) return true
        return super.onKeyShortcut(keyCode, event)
    }

    private val huaweiKeyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent == null) return
            val action = intent.action
            val extras = intent.extras
            Log.d("DigiTVKey", "BroadcastReceiver onReceive: action=$action, extras=$extras")
            var keyCode = intent.getIntExtra("android.intent.extra.KEY_CODE", -1).takeIf { it != -1 }
                ?: intent.getIntExtra("keycode", -1).takeIf { it != -1 }
                ?: intent.getIntExtra("keyCode", -1).takeIf { it != -1 }
                ?: intent.getIntExtra("code", -1).takeIf { it != -1 }
                ?: intent.getIntExtra("key_code", -1).takeIf { it != -1 }
                ?: intent.getIntExtra("value", -1).takeIf { it != -1 }
                ?: intent.getStringExtra("keycode")?.toIntOrNull()
                ?: intent.getStringExtra("keyCode")?.toIntOrNull()
                ?: -1

            if (keyCode == -1 && extras != null) {
                @Suppress("DEPRECATION")
                for (key in extras.keySet()) {
                    @Suppress("DEPRECATION")
                    val valObj = extras.get(key)
                    if (valObj is Int && valObj > 0) {
                        keyCode = valObj
                        break
                    }
                }
            }

            if (keyCode != -1) {
                Log.d("DigiTVKey", "Extracted keyCode=$keyCode (${android.view.KeyEvent.keyCodeToString(keyCode)}) from broadcast")
                val syntheticEvent = android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, keyCode)
                processActivityKey(syntheticEvent)
            }
        }
    }

    @OptIn(ExperimentalTvMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val filter = IntentFilter().apply {
            addAction("huawei.intent.action.ACTION_STB_GLOBAL_BUTTON")
            addAction("com.huawei.intent.action.STB_GLOBAL_BUTTON")
            addAction("com.huawei.android.intent.action.STB_GLOBAL_BUTTON")
            addAction("android.intent.action.STB_GLOBAL_BUTTON")
            addAction("huawei.intent.action.STB_GLOBAL_BUTTON")
            addAction("com.stb.intent.action.GLOBAL_BUTTON")
            addAction("com.huawei.stb.intent.action.GLOBAL_BUTTON")
            addAction("ACTION_STB_GLOBAL_BUTTON")
            addAction("android.intent.action.MEDIA_BUTTON")
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                registerReceiver(huaweiKeyReceiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                registerReceiver(huaweiKeyReceiver, filter)
            }
        } catch (e: Exception) {
            Log.w("MainActivity", "Gagal mendaftarkan huaweiKeyReceiver: ${e.message}")
        }
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
        intentState.value = intent
        lockDisplayMode()
        setContent {
            val bootstrapContext = LocalContext.current
            val bootstrapPrefs = remember { PlaylistPreferences(bootstrapContext) }
            var accentTheme by remember { mutableStateOf(AccentTheme.DEFAULT) }
            LaunchedEffect(Unit) { accentTheme = bootstrapPrefs.accentTheme.first() }
            DigiTVTheme(accent = accentTheme) {
                Surface(modifier = Modifier.fillMaxSize(), shape = RectangleShape) {
                    Box(modifier = Modifier.fillMaxSize().background(AppColors.Background)) {
                        val context = LocalContext.current
                        val prefs = remember { PlaylistPreferences(context) }
                        val db = remember { AppDatabase.get(context) }
                        val digiRepo = remember { DigiTvRepository(context) }
                        val secureStore = remember { SecureCredentialsStore(context) }
                        val scope = rememberCoroutineScope()
                        val savedPlaylistUrls by db.savedUrlDao().observeByType(SavedUrlType.PLAYLIST).collectAsState(initial = emptyList())
                        val savedEpgUrls by db.savedUrlDao().observeByType(SavedUrlType.EPG).collectAsState(initial = emptyList())
                        val favoriteIds by db.favoriteChannelDao().observeAllIds().collectAsState(initial = emptyList())

                        fun toggleFavorite(ch: Channel) {
                            scope.launch {
                                if (favoriteIds.contains(ch.id)) db.favoriteChannelDao().deleteById(ch.id)
                                else db.favoriteChannelDao().insert(FavoriteChannelEntity(channelId = ch.id, name = ch.name, thumbnail = ch.thumbnail))
                            }
                        }

                        val hiddenIds by db.hiddenChannelDao().observeAllIds().collectAsState(initial = emptyList())
                        val hiddenChannels by db.hiddenChannelDao().observeAll().collectAsState(initial = emptyList())

                        fun hideChannel(ch: Channel) {
                            scope.launch { db.hiddenChannelDao().insert(HiddenChannelEntity(channelId = ch.id, name = ch.name)) }
                        }

                        fun unhideChannel(entity: HiddenChannelEntity) {
                            scope.launch { db.hiddenChannelDao().unhide(entity.channelId) }
                        }

                        var channels by remember { mutableStateOf<List<Channel>>(emptyList()) }
                        val visibleChannels = remember(channels, hiddenIds) {
                            if (hiddenIds.isEmpty()) channels else channels.filterNot { it.id in hiddenIds }
                        }
                        var isLoading by remember { mutableStateOf(true) }
                        var settingsLoaded by remember { mutableStateOf(false) }
                        var errorMessage by remember { mutableStateOf<String?>(null) }
                        var playlistUrl by remember { mutableStateOf("https://iptv-org.github.io/iptv/countries/id.m3u") }
                        var localUri by remember { mutableStateOf<Uri?>(null) }
                        var lastChannelId by remember { mutableStateOf<String?>(null) }
                        var reloadKey by remember { mutableStateOf(0) }
                        // true = muat ulang di latar belakang: tanpa layar loading, tanpa mengganggu tontonan
                        var silentReload by remember { mutableStateOf(false) }
                        var epgUrl by remember { mutableStateOf("") }
                        var videoQuality by remember { mutableStateOf(VideoQuality.DEFAULT) }
                        var bufferDelaySeconds by remember { mutableStateOf(BufferDelayRange.DEFAULT_SECONDS) }
                        var epgClockTick by remember { mutableStateOf(0) }
                        // Dual mode (DigiTV Lab)
                        var sourceMode by remember { mutableStateOf(SourceMode.EXTERNAL) }
                        var apiOrigin by remember { mutableStateOf("") }
                        var digiUsername by remember { mutableStateOf("") }
                        var isInternalLoggedIn by remember { mutableStateOf(false) }
                        var accountStatusText by remember { mutableStateOf("") }
                        var accountStatusConfirmed by remember { mutableStateOf(false) }
                        var accountStatusNoticeDismissed by remember { mutableStateOf(false) }
                        var animationsEnabled by remember { mutableStateOf(true) }
                        var lastSessionCheckAtMs by remember { mutableStateOf(0L) }
                        var connectionHealthTick by remember { mutableStateOf(0) }
                        val screenStack = remember { mutableStateListOf<Screen>(Screen.Home) }
                        SideEffect {
                            isPlayerScreenActive = screenStack.lastOrNull() is Screen.Player
                            updateKeepScreenOn()
                        }

                        LaunchedEffect(intentState.value, channels) {
                            val intent = intentState.value ?: return@LaunchedEffect
                            val data = intent.data ?: return@LaunchedEffect
                            if (data.scheme == "digitv") {
                                when (data.host) {
                                    "play" -> {
                                        // Gunakan query parameter 'id' agar lebih aman untuk ID yang kompleks
                                        val chId = data.getQueryParameter("id") ?: data.lastPathSegment
                                        val target = channels.find { it.id == chId }
                                        if (target != null) {
                                            if (screenStack.lastOrNull() !is Screen.Player || (screenStack.last() as? Screen.Player)?.channel?.id != target.id) {
                                                screenStack.clear()
                                                screenStack.add(Screen.Home)
                                                screenStack.add(Screen.Player(target))
                                            }
                                            intentState.value = null 
                                        }
                                    }
                                    "home" -> {
                                        screenStack.clear()
                                        screenStack.add(Screen.Home)
                                        intentState.value = null
                                    }
                                }
                            }
                        }

                        fun push(screen: Screen) { screenStack.add(screen) }

                        fun replaceTop(screen: Screen) {
                            screenStack[screenStack.lastIndex] = screen
                        }

                        var globalNumberEntry by remember { mutableStateOf("") }
                        var showDigitOverlay by remember { mutableStateOf(false) }

                        fun zapRelative(delta: Int) {
                            if (visibleChannels.isEmpty()) return
                            val currentChannel = (screenStack.lastOrNull() as? Screen.Player)?.channel
                            val currentIndex = visibleChannels.indexOfFirst { it.id == currentChannel?.id }.coerceAtLeast(0)
                            val nextIndex = (currentIndex + delta).floorMod(visibleChannels.size)
                            val targetChannel = visibleChannels[nextIndex]
                            lastChannelId = targetChannel.id
                            scope.launch { prefs.saveLastChannelId(targetChannel.id) }
                            if (screenStack.lastOrNull() is Screen.Player) {
                                replaceTop(Screen.Player(targetChannel))
                            } else {
                                push(Screen.Player(targetChannel))
                            }
                        }

                        LaunchedEffect(globalNumberEntry) {
                            if (globalNumberEntry.isEmpty()) {
                                showDigitOverlay = false
                                return@LaunchedEffect
                            }
                            showDigitOverlay = true
                            delay(1200)
                            if (globalNumberEntry.isNotEmpty()) {
                                val num = globalNumberEntry.toIntOrNull()
                                globalNumberEntry = ""
                                showDigitOverlay = false
                                if (num != null && visibleChannels.isNotEmpty()) {
                                    val targetIndex = (num - 1).coerceIn(0, visibleChannels.lastIndex)
                                    val targetChannel = visibleChannels[targetIndex]
                                    lastChannelId = targetChannel.id
                                    scope.launch { prefs.saveLastChannelId(targetChannel.id) }
                                    if (screenStack.lastOrNull() is Screen.Player) {
                                        replaceTop(Screen.Player(targetChannel))
                                    } else {
                                        push(Screen.Player(targetChannel))
                                    }
                                }
                            }
                        }

                        DisposableEffect(visibleChannels, screenStack.lastOrNull()) {
                            onGlobalRemoteKey = labelHandler@{ event ->
                                if (PlayerKeyBridge.active) return@labelHandler false

                                val keyCode = event.keyCode
                                val isKeyDown = event.action == android.view.KeyEvent.ACTION_DOWN

                                val isUp = keyCode == android.view.KeyEvent.KEYCODE_CHANNEL_UP ||
                                    keyCode == android.view.KeyEvent.KEYCODE_PAGE_UP ||
                                    keyCode == android.view.KeyEvent.KEYCODE_MEDIA_NEXT ||
                                    keyCode == 166

                                val isDown = keyCode == android.view.KeyEvent.KEYCODE_CHANNEL_DOWN ||
                                    keyCode == android.view.KeyEvent.KEYCODE_PAGE_DOWN ||
                                    keyCode == android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS ||
                                    keyCode == 167

                                val digit = when (keyCode) {
                                    in android.view.KeyEvent.KEYCODE_0..android.view.KeyEvent.KEYCODE_9 ->
                                        (keyCode - android.view.KeyEvent.KEYCODE_0 + '0'.code).toChar()
                                    in android.view.KeyEvent.KEYCODE_NUMPAD_0..android.view.KeyEvent.KEYCODE_NUMPAD_9 ->
                                        (keyCode - android.view.KeyEvent.KEYCODE_NUMPAD_0 + '0'.code).toChar()
                                    else -> null
                                }

                                if (isUp || isDown || digit != null) {
                                    if (!isKeyDown) return@labelHandler true
                                    if (event.repeatCount > 0 && digit == null) return@labelHandler true

                                    if (digit != null) {
                                        globalNumberEntry = (globalNumberEntry + digit).take(4)
                                        return@labelHandler true
                                    }

                                    if (isUp || isDown) {
                                        if (visibleChannels.isNotEmpty()) {
                                            val targetChannel = visibleChannels.first()
                                            lastChannelId = targetChannel.id
                                            scope.launch { prefs.saveLastChannelId(targetChannel.id) }
                                            push(Screen.Player(targetChannel))
                                        }
                                        return@labelHandler true
                                    }
                                }

                                false
                            }
                            onDispose {
                                onGlobalRemoteKey = null
                            }
                        }

                        fun popOrExit(): Boolean {
                            return if (screenStack.size > 1) {
                                screenStack.removeAt(screenStack.lastIndex)
                                true
                            } else false
                        }

                        val continueWatching = remember(visibleChannels, lastChannelId) {
                            val last = visibleChannels.find { it.id == lastChannelId }
                            if (last != null) listOf(last) + visibleChannels.filter { it.id != last.id }.take(7)
                            else visibleChannels.take(8)
                        }
                        val popularForHome = remember(visibleChannels) { visibleChannels.take(24) }
                        val favoritesForHome = remember(visibleChannels, favoriteIds) {
                            if (favoriteIds.isEmpty()) emptyList()
                            else visibleChannels.filter { it.id in favoriteIds }
                        }

                        LaunchedEffect(favoritesForHome) {
                            TvLauncherHelper.updateFavoritesChannel(context, favoritesForHome)
                        }

                        LaunchedEffect(Unit) {
                            playlistUrl = prefs.lastUrl.first()
                            lastChannelId = prefs.lastChannelId.first()
                            epgUrl = prefs.epgUrl.first()
                            videoQuality = prefs.videoQuality.first()
                            bufferDelaySeconds = prefs.bufferDelaySeconds.first()
                            accentTheme = prefs.accentTheme.first()
                            animationsEnabled = prefs.animationsEnabled.first()
                            sourceMode = prefs.sourceMode.first()
                            apiOrigin = prefs.apiOrigin.first()
                            digiUsername = prefs.digiUsername.first()
                            isInternalLoggedIn = secureStore.isLoggedIn()
                            accountStatusText = secureStore.getAccountStatus().ifBlank {
                                if (isInternalLoggedIn) "Logged in" else ""
                            }
                            settingsLoaded = true
                        }

                        // Perbarui teks "dicek X dtk lalu" setiap detik saat login internal.
                        LaunchedEffect(settingsLoaded, sourceMode, isInternalLoggedIn) {
                            if (!settingsLoaded || sourceMode != SourceMode.INTERNAL || !isInternalLoggedIn) return@LaunchedEffect
                            while (true) {
                                connectionHealthTick++
                                delay(1000)
                            }
                        }

                        LaunchedEffect(settingsLoaded, sourceMode, epgUrl, isInternalLoggedIn, apiOrigin, reloadKey) {
                            if (!settingsLoaded) return@LaunchedEffect
                            try {
                                when (sourceMode) {
                                    SourceMode.EXTERNAL -> {
                                        if (epgUrl.isNotBlank()) EpgRepository.loadFromUrl(epgUrl)
                                        else EpgRepository.clear()
                                    }
                                    SourceMode.INTERNAL -> {
                                        if (isInternalLoggedIn && apiOrigin.isNotBlank()) {
                                            withContext(Dispatchers.IO) {
                                                digiRepo.loadEpg(apiOrigin)
                                            }
                                        } else {
                                            EpgRepository.clear()
                                        }
                                    }
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                // lastLoadError di EpgRepository / result message sudah cukup
                            }
                            epgClockTick++
                        }

                        LaunchedEffect(Unit) {
                            while (true) {
                                delay(60_000)
                                epgClockTick++
                            }
                        }

                        LaunchedEffect(settingsLoaded, sourceMode, playlistUrl, localUri, reloadKey, isInternalLoggedIn, apiOrigin) {
                            if (!settingsLoaded) return@LaunchedEffect
                            var silent = silentReload
                            silentReload = false
                            val previousStatusText = accountStatusText
                            val previousStatusConfirmed = accountStatusConfirmed
                            val cacheKey = "$sourceMode|$playlistUrl|$localUri|$apiOrigin"
                            // Buka aplikasi: tampilkan cache dulu, lalu perbarui diam-diam
                            if (!silent && channels.isEmpty()) {
                                val cached = withContext(Dispatchers.IO) {
                                    val allowed = sourceMode == SourceMode.EXTERNAL ||
                                        (digiRepo.isLoggedIn() && digiRepo.accountStatus().uppercase() !in setOf("BLOCKED", "SUSPENDED", "PENDING"))
                                    if (allowed) ChannelCache.load(context, cacheKey) else emptyList()
                                }
                                if (cached.isNotEmpty()) {
                                    channels = cached
                                    errorMessage = null
                                    isLoading = false
                                    silent = true
                                }
                            }
                            if (!silent) {
                                isLoading = true
                                errorMessage = null
                            }
                            try {
                                val result = withTimeout(15_000) {
                                    withContext(Dispatchers.IO) {
                                    when (sourceMode) {
                                        SourceMode.EXTERNAL -> {
                                            if (localUri != null) {
                                                val inputStream = context.contentResolver.openInputStream(localUri!!)
                                                val content = BufferedReader(InputStreamReader(inputStream)).readText()
                                                inputStream?.close()
                                                M3uParser.parse(content)
                                            } else {
                                                M3uParser.parseFromUrl(playlistUrl)
                                            }
                                        }
                                        SourceMode.INTERNAL -> {
                                            if (!digiRepo.isLoggedIn()) {
                                                emptyList()
                                            } else if (apiOrigin.isBlank()) {
                                                emptyList()
                                            } else {
                                                val apiResult = digiRepo.loadChannels(apiOrigin)
                                                if (!apiResult.success) {
                                                    val statusDetail = buildString {
                                                        append(apiResult.code)
                                                        val message = apiResult.message.ifBlank { "" }
                                                        if (message.isNotBlank() &&
                                                            !message.equals(apiResult.code, ignoreCase = true)
                                                        ) {
                                                            append(": ")
                                                            append(message)
                                                        }
                                                    }
                                                    if (accountStatusPresentation(statusDetail) != null) {
                                                        accountStatusText = statusDetail
                                                        accountStatusConfirmed = true
                                                        accountStatusNoticeDismissed = false
                                                        emptyList()
                                                    } else if (apiResult.code == "NETWORK_ERROR" ||
                                                        apiResult.code == "EMPTY_BODY"
                                                    ) {
                                                        accountStatusText =
                                                            "${apiResult.code}: ${apiResult.message}"
                                                        accountStatusConfirmed = false
                                                        accountStatusNoticeDismissed = false
                                                        emptyList()
                                                    } else {
                                                        throw Exception(apiResult.message.ifBlank { apiResult.code })
                                                    }
                                                } else {
                                                    val loaded = apiResult.data.orEmpty()
                                                    // 200 dengan daftar kosong juga jawaban untuk akun PENDING: hanya
                                                    // katalog berisi yang membuktikan ACTIVE (status lain datang dari watcher).
                                                    if (loaded.isNotEmpty() || !accountStatusText.equals("PENDING", ignoreCase = true)) {
                                                        accountStatusText = "ACTIVE"
                                                        accountStatusConfirmed = true
                                                        accountStatusNoticeDismissed = false
                                                    }
                                                    loaded
                                                }
                                            }
                                        }
                                    }
                                    }
                                }
                                if (silent && result.isEmpty() && (sourceMode == SourceMode.EXTERNAL || !accountStatusConfirmed)) {
                                    // Gangguan jaringan sesaat saat muat ulang senyap: pertahankan tampilan yang ada.
                                    accountStatusText = previousStatusText
                                    accountStatusConfirmed = previousStatusConfirmed
                                    return@LaunchedEffect
                                }
                                channels = result
                                withContext(Dispatchers.IO) {
                                    if (result.isNotEmpty()) ChannelCache.save(context, cacheKey, result)
                                    else ChannelCache.clear(context)
                                }
                                if (result.isNotEmpty()) {
                                    scope.launch(Dispatchers.IO) {
                                        TvLauncherHelper.updateHomeChannel(context, result)
                                    }
                                }
                                if (result.isEmpty()) {
                                    errorMessage = when (sourceMode) {
                                        SourceMode.EXTERNAL -> "Playlist kosong atau gagal dimuat"
                                        SourceMode.INTERNAL -> {
                                            if (!digiRepo.isLoggedIn()) "Belum login ke DigiTV Lab. Buka Pengaturan → Internal."
                                            else if (apiOrigin.isBlank()) "API Origin belum diisi."
                                            else "Katalog kosong atau akun belum aktif."
                                        }
                                    }
                                }
                            } catch (e: TimeoutCancellationException) {
                                if (!silent) {
                                    if (sourceMode == SourceMode.INTERNAL) {
                                        accountStatusText = "NETWORK_ERROR: Server tidak merespons dalam 15 detik"
                                        accountStatusConfirmed = false
                                    }
                                    errorMessage = "Server tidak merespons dalam 15 detik"
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                // Sesi ditolak server: jangan terus menampilkan katalog dari cache
                                if (sourceMode == SourceMode.INTERNAL && !digiRepo.isLoggedIn()) {
                                    ChannelCache.clear(context)
                                    channels = emptyList()
                                    isInternalLoggedIn = false
                                }
                                if (!silent) {
                                    if (sourceMode == SourceMode.INTERNAL) {
                                        accountStatusText = "NETWORK_ERROR: Server tidak merespons dalam 15 detik"
                                        accountStatusConfirmed = false
                                    }
                                    errorMessage = "Gagal memuat: ${e.message}"
                                }
                            } finally {
                                isLoading = false
                            }
                        }

                        BackHandler(enabled = screenStack.size > 1) { popOrExit() }

                        val isHomeScreen = screenStack.lastOrNull() == Screen.Home
                        // Pembaruan otomatis: selama layar tampil, pantau status akun/perangkat ke server. Saat aplikasi ke
                        // latar belakang pemantauan berhenti sendiri, dan lanjut lagi saat layar kembali tampil.
                        LaunchedEffect(settingsLoaded, sourceMode, isInternalLoggedIn, apiOrigin) {
                            if (!settingsLoaded || sourceMode != SourceMode.INTERNAL || !isInternalLoggedIn || apiOrigin.isBlank()) {
                                return@LaunchedEffect
                            }
                            this@MainActivity.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                                digiRepo.watchSession(apiOrigin).collect { event ->
                                    when (event) {
                                        is SessionEvent.Changed -> {
                                            accountStatusText = event.accountStatus
                                            accountStatusConfirmed = true
                                            accountStatusNoticeDismissed = false
                                            lastSessionCheckAtMs = digiRepo.lastSuccessfulPollAtMs
                                            if (!event.accountStatus.equals("ACTIVE", ignoreCase = true)) {
                                                // Hentikan tontonan: pemberitahuan status tampil di beranda.
                                                screenStack.clear()
                                                screenStack.add(Screen.Home)
                                            }
                                            if (event.reloadCatalog) {
                                                silentReload = true
                                                reloadKey++
                                            }
                                        }
                                        is SessionEvent.Heartbeat -> {
                                            lastSessionCheckAtMs = event.checkedAtMs
                                        }
                                        SessionEvent.Revoked -> {
                                            isInternalLoggedIn = false
                                            accountStatusText = "REVOKED"
                                            accountStatusConfirmed = true
                                            accountStatusNoticeDismissed = false
                                            lastSessionCheckAtMs = 0L
                                            channels = emptyList()
                                            ChannelCache.clear(context)
                                            errorMessage = null
                                            screenStack.clear()
                                            screenStack.add(Screen.Home)
                                        }
                                    }
                                }
                            }
                        }

                        // Layar penyiapan hanya muncul bila memang harus menunggu (belum ada cache)
                        var showLoading by remember { mutableStateOf(false) }
                        LaunchedEffect(isLoading) {
                            showLoading = false
                            if (isLoading) { delay(500); showLoading = true }
                        }

                        when {
                            isHomeScreen && isLoading -> if (showLoading) {
                                CatalogLoadingOverlay(
                                    isInternal = sourceMode == SourceMode.INTERNAL,
                                    animationsEnabled = animationsEnabled
                                )
                            }
                            isHomeScreen && sourceMode == SourceMode.INTERNAL &&
                                accountStatusConfirmed &&
                                !accountStatusNoticeDismissed &&
                                accountStatusPresentation(accountStatusText) != null -> {
                                AccountStatusOverlay(
                                    status = accountStatusText,
                                    onRetry = { reloadKey++ },
                                    onOpenSettings = { push(Screen.Settings) },
                                    animationsEnabled = animationsEnabled
                                )
                            }
                            isHomeScreen && errorMessage != null -> {
                                CatalogEmptyOverlay(
                                    message = errorMessage ?: "Terjadi kesalahan",
                                    isInternal = sourceMode == SourceMode.INTERNAL,
                                    accountStatus = accountStatusText,
                                    onRetry = { reloadKey++ },
                                    onOpenSettings = {
                                        errorMessage = null
                                        screenStack.clear()
                                        screenStack.add(Screen.Home)
                                        push(Screen.Settings)
                                    },
                                    animationsEnabled = animationsEnabled
                                )
                            }
                            else -> when (val current = screenStack.last()) {
                                is Screen.Settings -> {
                                    SettingsScreen(
                                        currentUrl = playlistUrl,
                                        currentEpgUrl = epgUrl,
                                        savedPlaylistUrls = savedPlaylistUrls,
                                        savedEpgUrls = savedEpgUrls,
                                        currentQuality = videoQuality,
                                        currentBufferDelaySeconds = bufferDelaySeconds,
                                        currentAccent = accentTheme,
                                        hiddenChannels = hiddenChannels,
                                        currentSourceMode = sourceMode,
                                        currentApiOrigin = apiOrigin,
                                        currentDigiUsername = digiUsername,
                                        isInternalLoggedIn = isInternalLoggedIn,
                                        accountStatusText = accountStatusText,
                                        connectionHealthText = remember(lastSessionCheckAtMs, connectionHealthTick, isInternalLoggedIn) {
                                            formatConnectionHealth(lastSessionCheckAtMs, isInternalLoggedIn)
                                        },
                                        currentAnimationsEnabled = animationsEnabled,
                                        onSourceModeChange = { mode ->
                                            sourceMode = mode
                                            scope.launch { prefs.saveSourceMode(mode) }
                                            if (mode == SourceMode.INTERNAL) {
                                                isInternalLoggedIn = secureStore.isLoggedIn()
                                                accountStatusText = secureStore.getAccountStatus().ifBlank {
                                                    if (isInternalLoggedIn) "ACTIVE" else ""
                                                }
                                                accountStatusNoticeDismissed = false
                                                reloadKey++
                                            }
                                        },
                                        onSaveApiOrigin = { origin ->
                                            apiOrigin = origin
                                            scope.launch { prefs.saveApiOrigin(origin) }
                                        },
                                        onSaveDigiUsername = { user ->
                                            digiUsername = user
                                            scope.launch { prefs.saveDigiUsername(user) }
                                        },
                                        onInternalRefresh = {
                                            if (secureStore.isLoggedIn()) {
                                                isInternalLoggedIn = true
                                                accountStatusText =
                                                    secureStore.getAccountStatus().ifBlank { "ACTIVE" }
                                                accountStatusNoticeDismissed = false
                                                reloadKey++
                                                screenStack.clear()
                                                screenStack.add(Screen.Home)
                                            }
                                        },
                                        onInternalLogin = { origin, username, password ->
                                            scope.launch {
                                                prefs.saveApiOrigin(origin)
                                                prefs.saveDigiUsername(username)
                                                apiOrigin = origin
                                                digiUsername = username
                                                if (origin.isBlank() || username.isBlank() || password.isBlank()) {
                                                    accountStatusText = "Origin, email, dan password wajib diisi"
                                                    return@launch
                                                }
                                                accountStatusText = "Sedang login..."
                                                val result = withContext(Dispatchers.IO) {
                                                    digiRepo.checkout(
                                                        origin = origin,
                                                        username = username,
                                                        password = password,
                                                        appVersion = BuildConfig.VERSION_NAME
                                                    )
                                                }
                                                if (result.success && result.data != null) {
                                                    isInternalLoggedIn = true
                                                    accountStatusText = result.data.accountStatus.ifBlank { "ACTIVE" }
                                                    accountStatusConfirmed = true
                                                    accountStatusNoticeDismissed = false
                                                    reloadKey++
                                                    screenStack.clear()
                                                    screenStack.add(Screen.Home)
                                                } else {
                                                    isInternalLoggedIn = digiRepo.isLoggedIn()
                                                    val detail = when (result.code) {
                                                        "DEVICE_TRANSFER_REQUIRED" -> {
                                                            val tid = result.errorDetails["transfer_id"].orEmpty()
                                                            val exp = result.errorDetails["expires_at"].orEmpty()
                                                            buildString {
                                                                append("Perangkat lain masih aktif. Setujui transfer di perangkat lama")
                                                                if (exp.isNotBlank()) append(" (berlaku s/d $exp)")
                                                                if (tid.isNotBlank()) append(". ID: $tid")
                                                                append(".")
                                                            }
                                                        }
                                                        "VALIDATION_FAILED" -> result.message.ifBlank { "Data login tidak valid" }
                                                        else -> result.message.ifBlank { result.code }
                                                    }
                                                    accountStatusText = "Gagal: $detail"
                                                    accountStatusConfirmed =
                                                        accountStatusPresentation(accountStatusText) != null
                                                }
                                            }
                                        },
                                        onInternalLogout = {
                                            digiRepo.logout(); ChannelCache.clear(context)
                                            isInternalLoggedIn = false
                                            accountStatusText = ""
                                            accountStatusConfirmed = false
                                            accountStatusNoticeDismissed = false
                                            channels = emptyList()
                                            scope.launch {
                                                // stay on settings; user can switch mode
                                            }
                                        },
                                        onUnhideChannel = { entity -> unhideChannel(entity) },
                                        onSaveUrl = { newUrl ->
                                            scope.launch {
                                                prefs.saveUrl(newUrl)
                                                db.savedUrlDao().upsertAndTouch(SavedUrlType.PLAYLIST, newUrl)
                                                playlistUrl = newUrl
                                                localUri = null
                                                screenStack.clear()
                                                screenStack.add(Screen.Home)
                                            }
                                        },
                                        onSaveLocalFile = { uri ->
                                            localUri = uri
                                            screenStack.clear()
                                            screenStack.add(Screen.Home)
                                        },
                                        onSaveEpgUrl = { newEpgUrl ->
                                            scope.launch {
                                                prefs.saveEpgUrl(newEpgUrl)
                                                if (newEpgUrl.isNotBlank()) db.savedUrlDao().upsertAndTouch(SavedUrlType.EPG, newEpgUrl)
                                                epgUrl = newEpgUrl
                                            }
                                        },
                                        onDeleteSavedPlaylist = { entity -> scope.launch { db.savedUrlDao().delete(entity) } },
                                        onDeleteSavedEpg = { entity -> scope.launch { db.savedUrlDao().delete(entity) } },
                                        onQualityChange = { q ->
                                            videoQuality = q
                                            scope.launch { prefs.saveVideoQuality(q) }
                                        },
                                        onBufferDelayChange = { seconds ->
                                            bufferDelaySeconds = seconds
                                            scope.launch { prefs.saveBufferDelaySeconds(seconds) }
                                        },
                                        onAccentChange = { theme ->
                                            accentTheme = theme
                                            scope.launch { prefs.saveAccentTheme(theme) }
                                        },
                                        onAnimationsEnabledChange = { enabled ->
                                            animationsEnabled = enabled
                                            scope.launch { prefs.saveAnimationsEnabled(enabled) }
                                        },
                                        onBack = { popOrExit() }
                                    )
                                }
                                is Screen.AllChannel -> {
                                    AllChannelScreen(
                                        channels = visibleChannels,
                                        epgClockTick = epgClockTick,
                                        favoriteIds = favoriteIds,
                                        onToggleFavorite = { ch -> toggleFavorite(ch) },
                                        onHideChannel = { ch -> hideChannel(ch) },
                                        onChannelClick = { ch ->
                                            push(Screen.Player(ch))
                                            scope.launch {
                                                prefs.saveLastChannelId(ch.id)
                                                lastChannelId = ch.id
                                                TvLauncherHelper.addToWatchNext(context, ch)
                                            }
                                        },
                                        onBack = { popOrExit() }
                                    )
                                }
                                is Screen.Player -> {
                                    PlayerScreen(
                                        channel = current.channel,
                                        allChannels = visibleChannels,
                                        epgClockTick = epgClockTick,
                                        videoQuality = videoQuality,
                                        bufferDelaySeconds = bufferDelaySeconds,
                                        isFavorite = current.channel.id in favoriteIds,
                                        favoriteIds = favoriteIds,
                                        onToggleFavorite = { toggleFavorite(current.channel) },
                                        onToggleFavoriteFor = { ch -> toggleFavorite(ch) },
                                        onHideChannel = { ch -> hideChannel(ch) },
                                        onChannelClick = { ch ->
                                            replaceTop(Screen.Player(ch))
                                            scope.launch {
                                                prefs.saveLastChannelId(ch.id)
                                                lastChannelId = ch.id
                                                TvLauncherHelper.addToWatchNext(context, ch)
                                            }
                                        },
                                        canReportIssue = sourceMode == SourceMode.INTERNAL &&
                                            accountStatusText.equals("ACTIVE", ignoreCase = true) &&
                                            current.channel.id.startsWith("digi:"),
                                        onReportIssue = { category, sourceKey ->
                                            withContext(Dispatchers.IO) {
                                                digiRepo.reportDiagnosticIssue(
                                                    origin = apiOrigin,
                                                    channelKey = current.channel.id.removePrefix("digi:"),
                                                    sourceKey = sourceKey,
                                                    category = category
                                                )
                                            }
                                        },
                                        onBack = { popOrExit() }
                                    )
                                }
                                Screen.Home -> {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        HomeScreen(
                                            continueWatching = continueWatching,
                                            popular = popularForHome,
                                            favorites = favoritesForHome,
                                            epgClockTick = epgClockTick,
                                            videoQuality = videoQuality,
                                            bufferDelaySeconds = bufferDelaySeconds,
                                            favoriteIds = favoriteIds,
                                            onToggleFavorite = { ch -> toggleFavorite(ch) },
                                            onHideChannel = { ch -> hideChannel(ch) },
                                            onChannelClick = { ch ->
                                                push(Screen.Player(ch))
                                                scope.launch {
                                                    prefs.saveLastChannelId(ch.id)
                                                    lastChannelId = ch.id
                                                    TvLauncherHelper.addToWatchNext(context, ch)
                                                }
                                            },
                                            onSettingsClick = { push(Screen.Settings) },
                                            onAllChannelClick = { push(Screen.AllChannel) }
                                        )
                                        val showAccountStatusNotice =
                                            sourceMode == SourceMode.INTERNAL &&
                                                accountStatusConfirmed &&
                                                !accountStatusNoticeDismissed &&
                                                accountStatusPresentation(accountStatusText) != null
                                        if (showAccountStatusNotice) {
                                            AccountStatusOverlay(
                                                status = accountStatusText,
                                                onRetry = { reloadKey++ },
                                                onOpenSettings = { push(Screen.Settings) },
                                                animationsEnabled = animationsEnabled
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        if (showDigitOverlay && globalNumberEntry.isNotEmpty()) {
                            GlobalDigitOverlay(numberEntry = globalNumberEntry)
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        updateKeepScreenOn()
        lockDisplayMode()
    }

    override fun onPause() {
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        super.onPause()
    }

    override fun onDestroy() {
        try {
            unregisterReceiver(huaweiKeyReceiver)
        } catch (_: Exception) { }
        super.onDestroy()
    }

    private fun updateKeepScreenOn() {
        if (isPlayerScreenActive && lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intentState.value = intent
    }

    private fun lockDisplayMode() {
        try {
            val display: Display? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) display
            else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            }
            val currentModeId = display?.mode?.modeId ?: return
            val params: WindowManager.LayoutParams = window.attributes
            if (params.preferredDisplayModeId != currentModeId) {
                params.preferredDisplayModeId = currentModeId
                window.attributes = params
            }
        } catch (e: Exception) {
            Log.w("MainActivity", "Gagal mengunci mode display: ${e.message}")
        }
    }
}

/** Teks kesehatan polling untuk Pengaturan, mis. "Terhubung · dicek 12 dtk lalu". */
private fun formatConnectionHealth(lastCheckAtMs: Long, isLoggedIn: Boolean): String {
    if (!isLoggedIn) return ""
    if (lastCheckAtMs <= 0L) return "Menunggu pengecekan server…"
    val seconds = ((System.currentTimeMillis() - lastCheckAtMs) / 1000L).coerceAtLeast(0L)
    val age = when {
        seconds < 5L -> "baru saja"
        seconds < 60L -> "$seconds dtk lalu"
        seconds < 3600L -> "${seconds / 60L} mnt lalu"
        else -> "${seconds / 3600L} jam lalu"
    }
    return "Terhubung · dicek $age"
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun GlobalDigitOverlay(numberEntry: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 36.dp, end = 52.dp),
        contentAlignment = Alignment.TopEnd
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
}

private fun Int.floorMod(m: Int): Int {
    val r = this % m
    return if (r < 0) r + m else r
}