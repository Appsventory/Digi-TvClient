package com.appsventory.digiapps.digitv.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Channel yang di-favoritkan user. Disimpan pakai channelId STABIL (lihat
 * M3uParser.kt — tvg-id kalau ada, fallback hash URL stream). Nama/logo
 * disimpan sebagai SNAPSHOT juga, biar kalau channel ini sempat gak ada di
 * playlist yang lagi aktif (misal abis ganti sumber), Home masih bisa kasih
 * tau "channel ini pernah difavoritkan" alih-alih hilang tanpa jejak.
 */
@Entity(tableName = "favorite_channels")
data class FavoriteChannelEntity(
    @PrimaryKey val channelId: String,
    val name: String,
    val thumbnail: String = "",
    val addedAt: Long = System.currentTimeMillis()
)
