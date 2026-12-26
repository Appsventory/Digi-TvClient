package com.appsventory.digiapps.digitv.data.digitv

import com.appsventory.digiapps.digitv.Channel
import com.appsventory.digiapps.digitv.ChannelSource

/** Hasil generik dari envelope API DigiTV v1. */
data class DigiApiResult<T>(
    val success: Boolean,
    val code: String,
    val message: String,
    val data: T? = null,
    val httpStatus: Int = 0,
    val requestId: String? = null,
    val errorDetails: Map<String, String> = emptyMap()
)

data class CheckoutRequest(
    val serverUrl: String,
    val username: String,
    val password: String,
    val installationKey: String,
    val label: String = "Android TV",
    val deviceModel: String = android.os.Build.MODEL ?: "Unknown",
    val platform: String = "android_tv",
    val appVersion: String = "1.0"
)

data class CheckoutData(
    val deviceId: String,
    val deviceKey: String,
    val accountStatus: String,
    val expiresIn: Long? = null
)

data class ApiStream(
    val sourceKey: String,
    val label: String,
    val streamUrl: String,
    val priority: Int
)

data class ApiChannel(
    val channelKey: String,
    val name: String,
    val description: String = "",
    val category: String = "",
    val sortOrder: Int = 0,
    val logoUrl: String = "",
    val streams: List<ApiStream> = emptyList()
) {
    fun toChannel(): Channel {
        val orderedSources = streams
            .filter { it.streamUrl.isNotBlank() }
            .sortedBy { it.priority }
            .distinctBy { it.streamUrl }
            .map {
                ChannelSource(
                    sourceKey = it.sourceKey,
                    label = it.label,
                    streamUrl = it.streamUrl,
                    priority = it.priority
                )
            }
        val best = orderedSources.firstOrNull()
        val normalizedCategory = category
            .split(",", ";")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(";")
        return Channel(
            id = "digi:$channelKey",
            name = name,
            thumbnail = logoUrl,
            streamUrl = best?.streamUrl.orEmpty(),
            isLive = true,
            group = normalizedCategory,
            tvgId = channelKey,
            tvgName = name,
            sourceKey = best?.sourceKey.orEmpty(),
            sources = orderedSources
        )
    }
}

data class ApiEpgItem(
    val channelKey: String,
    val externalChannelId: String = "",
    val startsAt: String,
    val endsAt: String,
    val title: String,
    val subtitle: String = "",
    val description: String = "",
    val category: String = ""
)

data class Pagination(
    val page: Int,
    val perPage: Int,
    val total: Int,
    val lastPage: Int
)

/** Versi katalog di server; berubah saat admin mengubah katalog, EPG, atau kebijakan akses. */
data class CatalogVersions(val catalog: Int, val epg: Int, val policy: Int)

/** Jawaban GET /api/v1/status: status akun + versi katalog + jeda polling yang diminta server. */
data class DeviceStatus(
    val accountStatus: String,
    val deviceState: String,
    val versions: CatalogVersions,
    val pollIntervalSeconds: Int
)

/** Kejadian yang dipantau selama aplikasi terbuka. */
sealed interface SessionEvent {
    /** Status akun berubah, dan/atau katalog di server berubah ([reloadCatalog]). */
    data class Changed(val accountStatus: String, val reloadCatalog: Boolean) : SessionEvent

    /** Poll sukses tanpa perubahan status/katalog — untuk indikator kesehatan koneksi. */
    data class Heartbeat(val accountStatus: String, val checkedAtMs: Long) : SessionEvent

    /** Admin mencabut perangkat ini: kredensial sudah dihapus dari penyimpanan. */
    data object Revoked : SessionEvent
}

