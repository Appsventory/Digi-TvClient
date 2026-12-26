package com.appsventory.digiapps.digitv.data

enum class VideoQuality(
    val label: String,
    val maxWidth: Int,
    val maxHeight: Int,
    val maxBitrateBps: Int
) {
    SD_480("480p (TV Kentang)", 854, 480, 1_200_000),
    HD_720("720p (TV Legen)", 1280, 720, 2_500_000),
    FHD_1080("1080p (TV Lumayan)", 1920, 1080, 6_000_000),
    AUTO("Automatic (TV Sultan)", Int.MAX_VALUE, Int.MAX_VALUE, Int.MAX_VALUE);

    companion object {
        val DEFAULT = HD_720

        fun fromName(name: String?): VideoQuality =
            entries.find { it.name == name } ?: DEFAULT
    }
}

/** Batas bawah/atas delay buffer live (detik). */
object BufferDelayRange {
    const val MIN_SECONDS = 5
    const val MAX_SECONDS = 30
    const val DEFAULT_SECONDS = 12
}
