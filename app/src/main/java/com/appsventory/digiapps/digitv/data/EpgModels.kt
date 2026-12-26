package com.appsventory.digiapps.digitv.data

/**
 * Satu acara/program di EPG (XMLTV <programme>).
 * startMs/endMs dalam epoch millis (UTC), gampang dibandingkan ke System.currentTimeMillis().
 */
data class EpgProgramme(
    val channelId: String,
    val title: String,
    val description: String = "",
    val startMs: Long,
    val endMs: Long
) {
    fun isNowAiring(nowMs: Long): Boolean = nowMs in startMs until endMs
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(1L)
    fun progress(nowMs: Long): Float =
        ((nowMs - startMs).toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
}

/** Hasil lookup Now/Next untuk satu channel. */
data class EpgNowNext(
    val now: EpgProgramme? = null,
    val next: EpgProgramme? = null
)
