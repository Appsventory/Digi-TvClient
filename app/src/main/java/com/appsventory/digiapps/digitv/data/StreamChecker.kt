package com.appsventory.digiapps.digitv.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

object StreamChecker {

    private val cache = mutableMapOf<String, Pair<Boolean, Long>>()
    private const val CACHE_TTL = 5 * 60 * 1000L // 5 menit
    private val semaphore = Semaphore(3) // max 3 request bersamaan (hemat RAM/CPU TV box)
    const val USER_AGENT = "DigiTV/1.0 (Linux; Android TV) ExoPlayerLib"
    suspend fun isAvailable(url: String, timeoutMs: Int = 2000): Boolean {
        if (url.isBlank()) return false

        val now = System.currentTimeMillis()
        cache[url]?.let { (result, time) ->
            if (now - time < CACHE_TTL) return result
        }

        return withContext(Dispatchers.IO) {
            semaphore.withPermit {
                try {
                    val connection = URL(url).openConnection() as HttpURLConnection
                    connection.connectTimeout = timeoutMs
                    connection.readTimeout = timeoutMs
                    connection.requestMethod = "HEAD"
                    connection.instanceFollowRedirects = true
                    connection.setRequestProperty("User-Agent", USER_AGENT)
                    connection.connect()

                    val code = connection.responseCode
                    connection.disconnect()

                    val ok = code in 200..399
                    cache[url] = ok to now
                    ok
                } catch (e: CancellationException) {
                    // Normal pas item di-scroll keluar layar sebelum 400ms delay
                    // debounce-nya kelar — JANGAN ditelan, atau fallback GET di
                    // bawah tetap kejalanin sia-sia buat channel yang udah gak
                    // relevan (defeat tujuan debounce itu sendiri).
                    throw e
                } catch (e: Exception) {
                    // Fallback ke GET kalau HEAD ditolak server
                    try {
                        val connection = URL(url).openConnection() as HttpURLConnection
                        connection.connectTimeout = timeoutMs
                        connection.readTimeout = timeoutMs
                        connection.requestMethod = "GET"
                        connection.instanceFollowRedirects = true
                        connection.setRequestProperty("User-Agent", USER_AGENT)
                        connection.connect()

                        val code = connection.responseCode
                        connection.disconnect()

                        val ok = code in 200..399
                        cache[url] = ok to now
                        ok
                    } catch (e2: CancellationException) {
                        throw e2
                    } catch (e2: Exception) {
                        cache[url] = false to now
                        false
                    }
                }
            }
        }
    }

    fun clearCache() {
        cache.clear()
    }
}
