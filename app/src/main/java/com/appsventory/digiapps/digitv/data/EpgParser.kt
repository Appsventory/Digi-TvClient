package com.appsventory.digiapps.digitv.data

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar
import java.util.TimeZone
import java.util.zip.GZIPInputStream

/**
 * Parser XMLTV (format standar EPG: <tv><programme start=.. stop=.. channel=..><title>).
 * Pakai XmlPullParser (streaming, bukan DOM) supaya tidak nyimpen seluruh file di memori —
 * penting buat TV box RAM kecil karena file EPG bisa berisi ribuan <programme> beberapa hari.
 *
 * Window dibatasi (default -2 jam s/d +48 jam dari sekarang) biar yang disimpan di RAM
 * cuma yang relevan buat Now/Next, bukan jadwal 7 hari penuh.
 */
object EpgParser {

    suspend fun parseFromUrl(
        url: String,
        windowBeforeMs: Long = 2 * 60 * 60 * 1000L,
        windowAfterMs: Long = 48 * 60 * 60 * 1000L
    ): Map<String, List<EpgProgramme>> {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 8000
        connection.readTimeout = 15000
        connection.instanceFollowRedirects = true
        connection.setRequestProperty("Accept-Encoding", "gzip")
        connection.connect()

        val raw = connection.inputStream
        val isGzip = url.endsWith(".gz", ignoreCase = true) ||
                connection.contentEncoding?.contains("gzip", ignoreCase = true) == true
        val stream: InputStream = if (isGzip) GZIPInputStream(raw) else raw

        return try {
            stream.use { parse(it, windowBeforeMs, windowAfterMs) }
        } finally {
            connection.disconnect()
        }
    }

    fun parse(
        input: InputStream,
        windowBeforeMs: Long,
        windowAfterMs: Long
    ): Map<String, List<EpgProgramme>> {
        val now = System.currentTimeMillis()
        val minMs = now - windowBeforeMs
        val maxMs = now + windowAfterMs

        val result = LinkedHashMap<String, MutableList<EpgProgramme>>()

        val parser: XmlPullParser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(input, null)

        var eventType = parser.eventType
        var inProgramme = false
        var curChannel = ""
        var curStart = 0L
        var curEnd = 0L
        var curTitle = ""
        var curDesc = ""
        var inTitle = false
        var inDesc = false

        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "programme" -> {
                            inProgramme = true
                            curChannel = parser.getAttributeValue(null, "channel") ?: ""
                            curStart = parseXmltvTime(parser.getAttributeValue(null, "start"))
                            curEnd = parseXmltvTime(parser.getAttributeValue(null, "stop"))
                            curTitle = ""
                            curDesc = ""
                        }
                        "title" -> if (inProgramme) inTitle = true
                        "desc" -> if (inProgramme) inDesc = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inTitle) curTitle += parser.text
                    if (inDesc) curDesc += parser.text
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "title" -> inTitle = false
                        "desc" -> inDesc = false
                        "programme" -> {
                            inProgramme = false
                            // Cuma simpan yang masuk window & channel id valid, biar hemat RAM
                            if (curChannel.isNotBlank() && curEnd > minMs && curStart < maxMs && curEnd > curStart) {
                                val list = result.getOrPut(curChannel) { mutableListOf() }
                                list.add(
                                    EpgProgramme(
                                        channelId = curChannel,
                                        title = curTitle.trim().ifBlank { "Tanpa judul" },
                                        description = curDesc.trim(),
                                        startMs = curStart,
                                        endMs = curEnd
                                    )
                                )
                            }
                        }
                    }
                }
            }
            eventType = parser.next()
        }

        // Urutkan tiap channel by startMs biar Now/Next gampang dicari
        result.values.forEach { list -> list.sortBy { it.startMs } }
        return result
    }

    /**
     * Format waktu XMLTV: "yyyyMMddHHmmss Z" contoh "20260819180000 +0700".
     * Offset boleh kosong (dianggap UTC).
     */
    private fun parseXmltvTime(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        val s = raw.trim()
        if (s.length < 14) return 0L

        return try {
            val year = s.substring(0, 4).toInt()
            val month = s.substring(4, 6).toInt()
            val day = s.substring(6, 8).toInt()
            val hour = s.substring(8, 10).toInt()
            val minute = s.substring(10, 12).toInt()
            val second = s.substring(12, 14).toInt()

            val offsetPart = if (s.length > 14) s.substring(14).trim() else ""
            val offsetMinutes = if (offsetPart.isNotEmpty() && offsetPart != "Z") {
                val sign = if (offsetPart.startsWith("-")) -1 else 1
                val digits = offsetPart.filter { it.isDigit() }
                val oh = digits.take(2).toIntOrNull() ?: 0
                val om = if (digits.length >= 4) digits.substring(2, 4).toIntOrNull() ?: 0 else 0
                sign * (oh * 60 + om)
            } else 0

            val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
            cal.clear()
            cal.set(year, month - 1, day, hour, minute, second)
            cal.timeInMillis - offsetMinutes * 60_000L
        } catch (e: Exception) {
            0L
        }
    }
}
