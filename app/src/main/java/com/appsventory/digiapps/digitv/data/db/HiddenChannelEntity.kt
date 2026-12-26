package com.appsventory.digiapps.digitv.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Channel yang disembunyikan user dari semua daftar (Home/All Channel/dst),
 * TANPA mengubah playlist sumber (URL m3u). Bisa dimunculkan lagi lewat
 * Pengaturan > Channel Tersembunyi.
 */
@Entity(tableName = "hidden_channels")
data class HiddenChannelEntity(
    @PrimaryKey val channelId: String,
    val name: String,           // snapshot nama, biar Settings bisa nampilin walau playlist ganti
    val hiddenAt: Long = System.currentTimeMillis()
)
