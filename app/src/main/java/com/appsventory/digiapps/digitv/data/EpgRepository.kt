package com.appsventory.digiapps.digitv.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Simpan hasil parse EPG di memori (map channelId -> list programme, sudah terurut).
 * Reload manual lewat loadFromUrl(); tidak auto-refresh biar tidak boros data/CPU
 * TV box — dipanggil sekali saat app start (lihat MainActivity) dan tiap ganti URL EPG.
 */
object EpgRepository {

    @Volatile
    private var programmesByChannel: Map<String, List<EpgProgramme>> = emptyMap()

    @Volatile
    var lastLoadError: String? = null
        private set

    @Volatile
    var isLoaded: Boolean = false
        private set

    suspend fun loadFromUrl(url: String) {
        if (url.isBlank()) {
            programmesByChannel = emptyMap()
            isLoaded = false
            return
        }
        try {
            val result = withContext(Dispatchers.IO) {
                EpgParser.parseFromUrl(url)
            }
            programmesByChannel = result
            isLoaded = true
            lastLoadError = null
        } catch (e: CancellationException) {
            // Sama seperti di MainActivity: dilempar normal pas LaunchedEffect(epgUrl)
            // dibatalkan karena epgUrl ganti lagi sebelum load lama selesai. WAJIB
            // dilempar ulang, jangan ditelan jadi "error".
            throw e
        } catch (e: Exception) {
            lastLoadError = e.message ?: "Gagal memuat EPG"
            // Biarkan data lama (kalau ada) tetap dipakai daripada dihapus semua
        }
    }

    fun clear() {
        programmesByChannel = emptyMap()
        isLoaded = false
        lastLoadError = null
    }

    /**
     * Isi EPG dari daftar program API DigiTV (timestamp UTC).
     * Key map = channel_key / tvgId yang sama dengan Channel.tvgId.
     */
    fun loadFromProgrammes(items: List<EpgProgramme>) {
        programmesByChannel = items
            .groupBy { it.channelId }
            .mapValues { (_, list) -> list.sortedBy { it.startMs } }
        isLoaded = items.isNotEmpty()
        lastLoadError = null
    }

    /** Now/Next untuk satu channel berdasarkan tvg-id. */
    fun nowNext(tvgId: String, nowMs: Long = System.currentTimeMillis()): EpgNowNext {
        if (tvgId.isBlank()) return EpgNowNext()
        val list = programmesByChannel[tvgId] ?: return EpgNowNext()

        var now: EpgProgramme? = null
        var next: EpgProgramme? = null
        for (i in list.indices) {
            val p = list[i]
            if (p.isNowAiring(nowMs)) {
                now = p
                next = list.getOrNull(i + 1)
                break
            }
            if (p.startMs > nowMs) {
                next = p
                break
            }
        }
        return EpgNowNext(now, next)
    }
}
