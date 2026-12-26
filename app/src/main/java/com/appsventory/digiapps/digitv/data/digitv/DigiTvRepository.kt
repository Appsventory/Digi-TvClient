package com.appsventory.digiapps.digitv.data.digitv

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.appsventory.digiapps.digitv.Channel
import com.appsventory.digiapps.digitv.BuildConfig
import com.appsventory.digiapps.digitv.data.EpgProgramme
import com.appsventory.digiapps.digitv.data.EpgRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Orkestrasi checkout + load katalog DigiTV Lab.
 */
class DigiTvRepository(
    private val context: Context,
    private val secure: SecureCredentialsStore = SecureCredentialsStore(context)
) {
    /** Epoch ms of the last successful status poll (0 = belum pernah). */
    @Volatile
    var lastSuccessfulPollAtMs: Long = 0L
        private set

    fun isLoggedIn(): Boolean = secure.isLoggedIn()

    fun accountStatus(): String = secure.getAccountStatus()

    fun logout() {
        secure.clearSession()
        lastSuccessfulPollAtMs = 0L
    }

    fun installationKey(): String = secure.getOrCreateInstallationKey()

    suspend fun checkout(
        origin: String,
        username: String,
        password: String,
        appVersion: String = "1.0"
    ): DigiApiResult<CheckoutData> {
        val client = DigiTvApiClient(origin = origin, deviceKey = null)
        val req = CheckoutRequest(
            serverUrl = origin,
            username = username,
            password = password,
            installationKey = secure.getOrCreateInstallationKey(),
            appVersion = appVersion
        )
        val result = client.checkout(req)
        if (result.success && result.data != null) {
            val data = result.data
            secure.saveDeviceKey(data.deviceKey)
            secure.saveDeviceId(data.deviceId)
            secure.saveAccountStatus(data.accountStatus)
        }
        return result
    }

    suspend fun loadChannels(origin: String): DigiApiResult<List<Channel>> {
        val key = secure.getDeviceKey()
            ?: return DigiApiResult(
                success = false,
                code = "NOT_LOGGED_IN",
                message = "Belum login. Silakan checkout dulu."
            )
        val client = DigiTvApiClient(origin = origin, deviceKey = key)
        val result = client.fetchAllChannels()
        if (!result.success) {
            val statusText = "${result.code} ${result.message}".lowercase()
            val accountStatusResult = statusText.contains("blocked") ||
                statusText.contains("block") ||
                statusText.contains("suspend") ||
                statusText.contains("inactive") ||
                statusText.contains("pending") ||
                statusText.contains("panding") ||
                statusText.contains("menunggu")
            when {
                statusText.contains("blocked") || statusText.contains("block") ||
                    statusText.contains("diblokir") -> secure.saveAccountStatus("BLOCKED")
                statusText.contains("suspend") || statusText.contains("inactive") ||
                    statusText.contains("ditangguhkan") -> secure.saveAccountStatus("SUSPENDED")
                statusText.contains("pending") || statusText.contains("panding") ||
                    statusText.contains("menunggu") -> secure.saveAccountStatus("PENDING")
            }
            if (result.httpStatus == 401 && !accountStatusResult) {
                secure.clearSession()
            }
            return DigiApiResult(
                success = false,
                code = result.code,
                message = result.message,
                httpStatus = result.httpStatus,
                requestId = result.requestId,
                errorDetails = result.errorDetails
            )
        }
        val channels = result.data
            .orEmpty()
            .sortedBy { it.sortOrder }
            .map { it.toChannel() }
            .filter { it.streamUrl.isNotBlank() }
        // 200 dengan daftar kosong juga jawaban untuk akun PENDING, jadi hanya katalog berisi yang
        // membuktikan ACTIVE. Perubahan status selanjutnya dilaporkan oleh watchSession().
        if (channels.isNotEmpty() || !secure.getAccountStatus().equals("PENDING", ignoreCase = true)) {
            secure.saveAccountStatus("ACTIVE")
        }
        return DigiApiResult(
            success = true,
            code = "OK",
            message = "ok",
            data = channels,
            httpStatus = 200
        )
    }

    /**
     * Memantau status akun dan perangkat selama kolektornya hidup (MainActivity menjalankannya hanya
     * saat layar tampil). Mengirim [SessionEvent.Changed] saat status akun atau versi katalog berubah, dan
     * [SessionEvent.Revoked] (setelah menghapus kredensial) bila perangkat dicabut. Gangguan jaringan
     * tidak mengubah apa pun; jeda polling dilipatgandakan sampai [MAX_BACKOFF_SECONDS].
     */
    // Disimpan di luar flow: perubahan saat aplikasi di latar belakang tetap terdeteksi ketika kembali.
    private var knownVersions: CatalogVersions? = null

    fun watchSession(origin: String): Flow<SessionEvent> = flow {
        var knownStatus = secure.getAccountStatus()
        var failures = 0
        while (true) {
            val key = secure.getDeviceKey() ?: return@flow
            val result = withContext(Dispatchers.IO) { DigiTvApiClient(origin = origin, deviceKey = key).fetchStatus() }
            val status = result.data
            var waitSeconds = DEFAULT_POLL_SECONDS
            if (result.success && status != null) {
                failures = 0
                lastSuccessfulPollAtMs = System.currentTimeMillis()
                waitSeconds = status.pollIntervalSeconds.coerceIn(MIN_POLL_SECONDS, MAX_POLL_SECONDS)
                // Status tersimpan kosong = belum pernah diketahui: jadikan patokan tanpa mengejutkan layar.
                val statusChanged = knownStatus.isNotBlank() && !status.accountStatus.equals(knownStatus, ignoreCase = true)
                val versionsChanged = knownVersions != null && knownVersions != status.versions
                knownVersions = status.versions
                if (!status.accountStatus.equals(knownStatus, ignoreCase = true)) {
                    knownStatus = status.accountStatus
                    secure.saveAccountStatus(status.accountStatus)
                }
                if (statusChanged || versionsChanged) {
                    emit(SessionEvent.Changed(status.accountStatus, reloadCatalog = versionsChanged))
                } else {
                    // Poll sukses tanpa perubahan: tetap beri sinyal agar UI bisa perbarui "dicek X lalu".
                    emit(SessionEvent.Heartbeat(status.accountStatus, lastSuccessfulPollAtMs))
                }
            } else if (result.httpStatus == 401) {
                secure.clearSession()
                emit(SessionEvent.Revoked)
                return@flow
            } else {
                failures++
                waitSeconds = minOf(MAX_BACKOFF_SECONDS, DEFAULT_POLL_SECONDS shl minOf(failures, 3))
            }
            delay(waitSeconds * 1000L)
        }
    }

    suspend fun reportDiagnosticIssue(
        origin: String,
        channelKey: String,
        sourceKey: String,
        category: String
    ): DigiApiResult<Int> {
        val key = secure.getDeviceKey()
            ?: return DigiApiResult(
                success = false,
                code = "NOT_LOGGED_IN",
                message = "Belum login ke DigiTV Lab."
            )
        val playerCode = when (category) {
            "player" -> "E_PLAYBACK_FAILED"
            "source" -> "E_SOURCE_ISSUE"
            "network" -> "E_NETWORK_ISSUE"
            else -> "E_UNKNOWN"
        }
        val result = DigiTvApiClient(origin = origin, deviceKey = key)
            .reportDiagnosticIssue(
                category = category,
                channelKey = channelKey,
                sourceKey = sourceKey,
                appVersion = BuildConfig.VERSION_NAME,
                occurredAt = reportTimestampNow(),
                networkType = currentNetworkType(),
                playerCode = playerCode
            )
        if (!result.success && result.httpStatus == 401) {
            secure.clearSession()
        }
        return result
    }

    private fun currentNetworkType(): String {
        val connectivityManager =
            context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return "unknown"
        val network = connectivityManager.activeNetwork ?: return "unknown"
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return "unknown"
        return when {
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "wifi"
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "ethernet"
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "cellular"
            else -> "unknown"
        }
    }

    private fun reportTimestampNow(): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return formatter.format(System.currentTimeMillis())
    }


    suspend fun loadEpg(origin: String): DigiApiResult<Int> {
        val key = secure.getDeviceKey()
            ?: return DigiApiResult(
                success = false,
                code = "NOT_LOGGED_IN",
                message = "Belum login."
            )
        val client = DigiTvApiClient(origin = origin, deviceKey = key)
        val result = client.fetchAllEpg()
        if (!result.success) {
            if (result.httpStatus == 401) secure.clearSession()
            return DigiApiResult(
                success = false,
                code = result.code,
                message = result.message,
                httpStatus = result.httpStatus,
                requestId = result.requestId
            )
        }
        val programmes = result.data.orEmpty().mapNotNull { item ->
            val start = parseUtcTimestamp(item.startsAt) ?: return@mapNotNull null
            val end = parseUtcTimestamp(item.endsAt) ?: return@mapNotNull null
            EpgProgramme(
                channelId = item.channelKey,
                title = item.title.ifBlank { "Program" },
                description = item.description.ifBlank { item.subtitle },
                startMs = start,
                endMs = end
            )
        }
        EpgRepository.loadFromProgrammes(programmes)
        return DigiApiResult(success = true, code = "OK", message = "ok", data = programmes.size, httpStatus = 200)
    }

    private fun parseUtcTimestamp(raw: String): Long? {
        if (raw.isBlank()) return null
        val value = raw.trim()
        // API guide: "YYYY-MM-DD HH:MM:SS" treated as UTC
        val patterns = arrayOf(
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss"
        )
        for (pattern in patterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US)
                sdf.timeZone = TimeZone.getTimeZone("UTC")
                sdf.isLenient = false
                return sdf.parse(value)?.time
            } catch (_: Exception) {
                // try next
            }
        }
        return null
    }


    private companion object {
        const val DEFAULT_POLL_SECONDS = 30
        const val MIN_POLL_SECONDS = 10
        const val MAX_POLL_SECONDS = 300
        const val MAX_BACKOFF_SECONDS = 120
    }
}
