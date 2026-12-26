package com.appsventory.digiapps.digitv.data

import com.appsventory.digiapps.digitv.Channel
import java.net.URL

object M3uParser {

    private fun cleanName(raw: String): String {
        return raw
            // Hapus (720p), (1080p), (480p), dll
            .replace(Regex("""\s*\(\d{3,4}p\)""", RegexOption.IGNORE_CASE), "")
            // Hapus [Not 24/7], [Geo-blocked], [Something], dll
            .replace(Regex("""\s*\[[^\]]*\]"""), "")
            // Hapus spasi berlebih
            .replace(Regex("""\s+"""), " ")
            .trim()
    }
    fun parse(content: String): List<Channel> {
        val channels = mutableListOf<Channel>()
        val lines = content.lines()

        // ===== PENGHITUNG TABRAKAN ID =====
        // Playlist gabungan (kayak yang gabungin banyak sumber/region) sering
        // pakai tvg-id yang SAMA buat channel yang BEDA — contoh nyata:
        // tvg-id="TVRI.id" dipakai bareng buat TVRI Nasional, TVRI Aceh, TVRI
        // Lampung, dst sekaligus (puluhan channel, 1 tvg-id). Kalau dibiarin,
        // Channel.id jadi duplikat, dan Compose LazyColumn/LazyVerticalGrid
        // (butuh key unik per item) CRASH KERAS pas nampilin list-nya — ini
        // yang bikin app "keluar sendiri" tanpa pesan error (crash-nya di
        // lapisan UI, bukan di parsing, jadi gak ketangkep try/catch parsing).
        val idOccurrence = mutableMapOf<String, Int>()

        var name = ""
        var logo = ""
        var group = ""
        var tvgId = ""
        var tvgName = ""
        var id = 0

        for (line in lines) {
            val trimmed = line.trim()

            if (trimmed.startsWith("#EXTINF:", ignoreCase = true)) {
                // Ambil nama (setelah koma terakhir)
                name = cleanName(trimmed.substringAfterLast(",").trim())

                // Ambil atribut
                logo = extractAttr(trimmed, "tvg-logo")
                group = extractAttr(trimmed, "group-title")
                tvgId = extractAttr(trimmed, "tvg-id")
                tvgName = extractAttr(trimmed, "tvg-name")

            } else if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                id++
                // ID stabil: pakai tvg-id kalau ada, fallback hash URL stream
                // kalau tidak ada — biar favorit/riwayat gak putus tiap ganti
                // playlist (channel yang sama, ID-nya tetap sama).
                val baseId = if (tvgId.isNotBlank()) "tvg:$tvgId" else "url:${trimmed.hashCode()}"

                // Kalau baseId ini SUDAH kepakai channel lain sebelumnya di
                // parse yang sama (kasus tvg-id dobel di atas), kasih akhiran
                // #2, #3, dst — WAJIB unik, tapi tetap deterministik (playlist
                // yang sama menghasilkan urutan akhiran yang sama tiap reload).
                val occurrence = (idOccurrence[baseId] ?: 0) + 1
                idOccurrence[baseId] = occurrence
                val stableId = if (occurrence == 1) baseId else "$baseId#$occurrence"

                channels.add(
                    Channel(
                        id = stableId,
                        name = name.ifBlank { "Channel $id" },
                        thumbnail = logo,
                        streamUrl = trimmed,
                        isLive = true,
                        group = group,
                        tvgId = tvgId,
                        tvgName = tvgName
                    )
                )
                // reset
                name = ""
                logo = ""
                group = ""
                tvgId = ""
                tvgName = ""
            }
        }
        return channels
    }

    private fun extractAttr(line: String, key: String): String {
        val regex = """$key="([^"]*)"""".toRegex(RegexOption.IGNORE_CASE)
        return regex.find(line)?.groupValues?.getOrNull(1)?.trim() ?: ""
    }

    suspend fun parseFromUrl(url: String): List<Channel> {
        return try {
            val connection = URL(url).openConnection().apply { connectTimeout = 10_000; readTimeout = 15_000 }
            val content = connection.getInputStream().bufferedReader().use { it.readText() }
            parse(content)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e // normal pas coroutine dibatalkan (mis. ganti URL lagi), bukan error
        } catch (e: Exception) {
            emptyList()
        }
    }
}