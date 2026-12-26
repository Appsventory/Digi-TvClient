package com.appsventory.digiapps.digitv.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class SavedUrlType { PLAYLIST, EPG }

/**
 * Satu entri URL yang pernah disimpan user (playlist m3u atau EPG xmltv).
 * Disimpan permanen di database lokal (Room/SQLite) supaya bisa dipilih lagi
 * lain kali tanpa ngetik ulang — beda dari DataStore yang cuma nyimpen 1 nilai
 * "lagi aktif sekarang", ini nyimpen SELURUH riwayat yang pernah dipakai.
 */
@Entity(tableName = "saved_urls")
data class SavedUrlEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: SavedUrlType,
    val url: String,
    val label: String = "",       // nama custom optional, kalau kosong tampilkan URL-nya
    val addedAt: Long = System.currentTimeMillis(),
    val lastUsedAt: Long = System.currentTimeMillis()
)
