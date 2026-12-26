package com.appsventory.digiapps.digitv.data.digitv

import android.util.Log
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Client HTTP untuk DigiTV Lab API v1.
 * Base URL = origin + /api/v1
 */
class DigiTvApiClient(
    private val origin: String,
    private val deviceKey: String? = null
) {
    private val baseUrl: String = origin.trim().trimEnd('/') + "/api/v1"

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    fun checkout(req: CheckoutRequest): DigiApiResult<CheckoutData> {
        val body = JSONObject().apply {
            put("server_url", req.serverUrl.trim().trimEnd('/'))
            put("username", req.username)
            put("password", req.password)
            put("installation", JSONObject().apply {
                put("label", req.label)
                put("device_model", req.deviceModel)
                put("platform", req.platform)
                put("app_version", req.appVersion)
                put("installation_key", req.installationKey)
            })
        }
        val (code, json, http) = post("$baseUrl/checkout", body, bearer = null)
        return parseEnvelope(code, json, http) { data ->
            CheckoutData(
                deviceId = data.optString("device_id"),
                deviceKey = data.optString("device_key"),
                accountStatus = data.optString("account_status", "UNKNOWN"),
                expiresIn = if (data.has("expires_in") && !data.isNull("expires_in")) data.optLong("expires_in") else null
            )
        }
    }

    fun reportDiagnosticIssue(
        category: String,
        channelKey: String,
        sourceKey: String?,
        appVersion: String,
        occurredAt: String,
        networkType: String,
        playerCode: String
    ): DigiApiResult<Int> {
        val body = JSONObject().apply {
            put("category", category)
            put("channel_key", channelKey)
            if (!sourceKey.isNullOrBlank()) put("source_key", sourceKey)
            put("app_version", appVersion)
            put("occurred_at", occurredAt)
            put("metadata", JSONObject().apply {
                put("network_type", networkType)
                put("player_code", playerCode)
            })
        }
        val (code, json, http) = post("$baseUrl/report", body, bearer = deviceKey)
        return parseEnvelope(code, json, http) { data ->
            data.optInt("report_id")
        }
    }

    fun fetchAllChannels(perPage: Int = 100): DigiApiResult<List<ApiChannel>> {
        val all = mutableListOf<ApiChannel>()
        var page = 1
        var lastPage = 1
        do {
            val result = fetchChannelsPage(page, perPage.coerceIn(1, 100))
            if (!result.success) {
                return DigiApiResult(
                    success = false,
                    code = result.code,
                    message = result.message,
                    httpStatus = result.httpStatus,
                    requestId = result.requestId,
                    errorDetails = result.errorDetails
                )
            }
            all += result.data.orEmpty()
            // Pagination disimpan di meta / data — coba baca last_page dari response terakhir via internal
            lastPage = result.errorDetails["last_page"]?.toIntOrNull() ?: page
            page++
        } while (page <= lastPage)
        return DigiApiResult(success = true, code = "OK", message = "ok", data = all, httpStatus = 200)
    }

    /**
     * Heartbeat ringan: 200 melaporkan status akun apa pun (termasuk PENDING/SUSPENDED/BLOCKED);
     * 401 berarti kunci perangkat tidak valid atau perangkat dicabut.
     */
    fun fetchStatus(): DigiApiResult<DeviceStatus> {
        val (code, json, http) = get("$baseUrl/status", bearer = deviceKey)
        return parseEnvelope(code, json, http) { data ->
            val versions = data.optJSONObject("versions")
            DeviceStatus(
                accountStatus = data.optString("account_status", ""),
                deviceState = data.optString("device_state", ""),
                versions = CatalogVersions(
                    catalog = versions?.optInt("catalog") ?: 0,
                    epg = versions?.optInt("epg") ?: 0,
                    policy = versions?.optInt("policy") ?: 0
                ),
                pollIntervalSeconds = data.optInt("poll_interval_seconds", 30)
            )
        }
    }

    fun fetchChannelsPage(page: Int, perPage: Int): DigiApiResult<List<ApiChannel>> {
        val url = "$baseUrl/channel?page=$page&per_page=$perPage"
        val (code, json, http) = get(url, bearer = deviceKey)
        var lastPage = 1
        val result = parseEnvelope(code, json, http) { data ->
            val pagination = data.optJSONObject("pagination")
            if (pagination != null) {
                lastPage = pagination.optInt("last_page", 1)
            }
            val arr = data.optJSONArray("channels") ?: JSONArray()
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(parseChannel(o))
                }
            }
        }
        // sisipkan last_page agar fetchAllChannels bisa loop
        return result.copy(errorDetails = result.errorDetails + ("last_page" to lastPage.toString()))
    }

    fun fetchAllEpg(perPage: Int = 100): DigiApiResult<List<ApiEpgItem>> {
        val all = mutableListOf<ApiEpgItem>()
        var page = 1
        var lastPage = 1
        do {
            val result = fetchEpgPage(page, perPage.coerceIn(1, 100))
            if (!result.success) {
                return DigiApiResult(
                    success = false,
                    code = result.code,
                    message = result.message,
                    httpStatus = result.httpStatus,
                    requestId = result.requestId,
                    errorDetails = result.errorDetails
                )
            }
            all += result.data.orEmpty()
            lastPage = result.errorDetails["last_page"]?.toIntOrNull() ?: page
            page++
        } while (page <= lastPage)
        return DigiApiResult(success = true, code = "OK", message = "ok", data = all, httpStatus = 200)
    }

    fun fetchEpgPage(page: Int, perPage: Int): DigiApiResult<List<ApiEpgItem>> {
        val url = "$baseUrl/epg?page=$page&per_page=$perPage"
        val (code, json, http) = get(url, bearer = deviceKey)
        var lastPage = 1
        val result = parseEnvelope(code, json, http) { data ->
            val pagination = data.optJSONObject("pagination")
            if (pagination != null) {
                lastPage = pagination.optInt("last_page", 1)
            }
            val arr = data.optJSONArray("epg") ?: JSONArray()
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        ApiEpgItem(
                            channelKey = o.optString("channel_key"),
                            externalChannelId = o.optString("external_channel_id"),
                            startsAt = o.optString("starts_at"),
                            endsAt = o.optString("ends_at"),
                            title = o.optString("title"),
                            subtitle = o.optString("subtitle"),
                            description = o.optString("description"),
                            category = o.optString("category")
                        )
                    )
                }
            }
        }
        return result.copy(errorDetails = result.errorDetails + ("last_page" to lastPage.toString()))
    }

    private fun parseChannel(o: JSONObject): ApiChannel {
        val streamsArr = o.optJSONArray("streams") ?: JSONArray()
        val streams = buildList {
            for (i in 0 until streamsArr.length()) {
                val s = streamsArr.getJSONObject(i)
                add(
                    ApiStream(
                        sourceKey = s.optString("source_key"),
                        label = s.optString("label"),
                        streamUrl = s.optString("stream_url"),
                        priority = s.optInt("priority", 100)
                    )
                )
            }
        }
        return ApiChannel(
            channelKey = o.optString("channel_key"),
            name = o.optString("name"),
            description = o.optString("description"),
            category = o.optString("category"),
            sortOrder = o.optInt("sort_order", 0),
            // Warna latar logo dititipkan di fragment URL (tidak ikut terkirim ke server)
            logoUrl = resolveLogoUrl(o.optString("logo_url")).let { url ->
                val color = o.optString("logo_background_color")
                if (url.isBlank() || !color.startsWith("#")) url else "$url$color"
            },
            streams = streams
        )
    }

    private fun resolveLogoUrl(logoUrl: String): String {
        val value = logoUrl.trim()
        if (value.isBlank()) return ""
        if (value.startsWith("https://", ignoreCase = true) ||
            value.startsWith("http://", ignoreCase = true)
        ) {
            return value
        }
        return origin.trim().trimEnd('/') + "/" + value.trimStart('/')
    }

    private fun <T> parseEnvelope(
        codeHint: String,
        json: JSONObject?,
        http: Int,
        mapData: (JSONObject) -> T
    ): DigiApiResult<T> {
        if (json == null) {
            return DigiApiResult(
                success = false,
                code = if (http == 0) "NETWORK_ERROR" else "EMPTY_BODY",
                message = "Respons kosong atau tidak valid (HTTP $http)",
                httpStatus = http
            )
        }
        val success = json.optBoolean("success", http in 200..299)
        val code = json.optString("code", codeHint.ifBlank { if (success) "OK" else "ERROR" })
        val message = json.optString("message", "")
        val requestId = json.optJSONObject("meta")?.optString("request_id")
            ?: json.optString("request_id").takeIf { it.isNotBlank() }

        if (!success) {
            val details = mutableMapOf<String, String>()
            val err = json.optJSONObject("error")
            if (err != null) {
                val d = err.optJSONObject("details")
                if (d != null) {
                    d.keys().forEach { k -> details[k] = d.optString(k) }
                }
                // transfer_id dll kadang langsung di details
            }
            return DigiApiResult(
                success = false,
                code = code,
                message = message.ifBlank { err?.optString("message") ?: "Gagal" },
                httpStatus = http,
                requestId = requestId,
                errorDetails = details
            )
        }

        val dataObj = json.optJSONObject("data")
        return try {
            val mapped = if (dataObj != null) mapData(dataObj) else mapData(JSONObject())
            DigiApiResult(
                success = true,
                code = code,
                message = message.ifBlank { "ok" },
                data = mapped,
                httpStatus = http,
                requestId = requestId
            )
        } catch (e: Exception) {
            Log.e(TAG, "parse data failed", e)
            DigiApiResult(
                success = false,
                code = "PARSE_ERROR",
                message = e.message ?: "Gagal parse data",
                httpStatus = http,
                requestId = requestId
            )
        }
    }

    private fun get(url: String, bearer: String?): Triple<String, JSONObject?, Int> {
        val builder = Request.Builder()
            .url(url)
            .get()
            .header("Accept", "application/json")
        if (!bearer.isNullOrBlank()) {
            builder.header("Authorization", "Bearer $bearer")
        }
        return execute(builder.build())
    }

    private fun post(url: String, body: JSONObject, bearer: String?): Triple<String, JSONObject?, Int> {
        val media = "application/json; charset=utf-8".toMediaType()
        val builder = Request.Builder()
            .url(url)
            .post(body.toString().toRequestBody(media))
            .header("Accept", "application/json")
            .header("Content-Type", "application/json")
        if (!bearer.isNullOrBlank()) {
            builder.header("Authorization", "Bearer $bearer")
        }
        return execute(builder.build())
    }

    private fun execute(request: Request): Triple<String, JSONObject?, Int> {
        return try {
            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                val json = if (raw.isNotBlank()) {
                    try {
                        JSONObject(raw)
                    } catch (_: Exception) {
                        null
                    }
                } else null
                val code = json?.optString("code").orEmpty()
                Triple(code, json, response.code)
            }
        } catch (e: Exception) {
            Log.e(TAG, "HTTP ${request.method} ${request.url} failed", e)
            Triple("NETWORK_ERROR", null, 0)
        }
    }

    companion object {
        private const val TAG = "DigiTvApiClient"
    }
}
