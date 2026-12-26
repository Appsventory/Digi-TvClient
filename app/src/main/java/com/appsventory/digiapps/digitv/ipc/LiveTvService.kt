package com.appsventory.digiapps.digitv.ipc

import android.app.Service
import android.content.Intent
import com.appsventory.digiapps.digitv.Channel
import com.appsventory.digiapps.digitv.data.*
import com.appsventory.digiapps.digitv.data.db.AppDatabase
import com.appsventory.digiapps.digitv.data.digitv.DigiTvRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.concurrent.thread
import org.json.JSONArray
import org.json.JSONObject

class LiveTvService : Service() {
    private var cache: List<Channel> = emptyList()
    private var cacheKey = ""
    private var cacheAt = 0L

    private val binder = object : ILiveTvService.Stub() {
        override fun getLiveTv(limit: Int): String = synchronized(this@LiveTvService) {
            try {
                runBlocking { withTimeout(15_000) { snapshot(limit.coerceIn(1, 120)) } }
            } catch (e: Exception) {
                JSONObject().put("error", "Gagal memuat channel Digi TV").toString()
            }
        }
    }

    override fun onBind(intent: Intent?) = binder

    private suspend fun snapshot(limit: Int): String {
        val prefs = PlaylistPreferences(applicationContext)
        val mode = prefs.sourceMode.first()
        val url = prefs.lastUrl.first()
        val origin = prefs.apiOrigin.first()
        val repo = DigiTvRepository(applicationContext)
        val loggedIn = repo.isLoggedIn()
        // Ikut berubah saat Digi TV memuat katalog baru, agar Digi Home tidak memakai data lama
        val key = "$mode|$url|$origin|$loggedIn|${ChannelCache.lastModified(applicationContext)}"
        if (key != cacheKey || System.currentTimeMillis() - cacheAt > 5 * 60_000) {
            // ponytail: file playlist lokal tidak dibaca di sini (izin URI milik Activity)
            cache = if (mode == SourceMode.EXTERNAL) M3uParser.parseFromUrl(url)
                else if (loggedIn && origin.isNotBlank()) repo.loadChannels(origin).data.orEmpty()
                else emptyList()
            // EPG dimuat terpisah agar daftar channel tidak menunggu; tampil pada refresh berikutnya
            val epgUrl = prefs.epgUrl.first()
            thread {
                runCatching {
                    runBlocking {
                        if (mode == SourceMode.INTERNAL) { if (loggedIn && origin.isNotBlank()) repo.loadEpg(origin) }
                        else if (epgUrl.isNotBlank()) EpgRepository.loadFromUrl(epgUrl)
                    }
                }
            }
            cacheKey = key
            cacheAt = if (cache.isEmpty()) 0L else System.currentTimeMillis()
        }
        val hidden = AppDatabase.get(applicationContext).hiddenChannelDao().observeAllIds().first().toSet()
        val favorites = AppDatabase.get(applicationContext).favoriteChannelDao().observeAllIds().first().toSet()
        val list = JSONArray()
        // ponytail: dibatasi agar muat di transaksi Binder (1 MB); tambah paging bila perlu semua
        // Favorit selalu ikut terkirim, sisanya mengisi kuota
        val visible = cache.filterNot { it.id in hidden }
        val chosen = visible.sortedByDescending { it.id in favorites }.take(limit).map { it.id }.toSet()
        visible.filter { it.id in chosen }.forEach { c ->
            val epg = EpgRepository.nowNext(c.tvgId)
            val normalizedGroup = c.group
                .split(",", ";")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .joinToString(";")
            val categories = JSONArray().apply {
                normalizedGroup.split(";").filter { it.isNotBlank() }.forEach(::put)
            }
            list.put(JSONObject()
                .put("id", c.id).put("fav", c.id in favorites).put("name", c.name).put("logo", c.thumbnail)
                .put("group", normalizedGroup).put("categories", categories)
                .put("now", epg.now?.title ?: "").put("start", epg.now?.startMs ?: 0L)
                .put("end", epg.now?.endMs ?: 0L).put("next", epg.next?.title ?: ""))
        }
        val error = if (list.length() == 0) "Belum ada channel. Buka Digi TV untuk login atau atur playlist." else ""
        return JSONObject().put("error", error).put("channels", list).toString()
    }
}
