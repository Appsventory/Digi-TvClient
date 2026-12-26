package com.appsventory.digiapps.digitv.data

import android.annotation.SuppressLint
import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.util.Log
import androidx.core.content.res.ResourcesCompat
import androidx.tvprovider.media.tv.Channel
import androidx.tvprovider.media.tv.ChannelLogoUtils
import androidx.tvprovider.media.tv.PreviewProgram
import androidx.tvprovider.media.tv.TvContractCompat
import androidx.tvprovider.media.tv.WatchNextProgram
import com.appsventory.digiapps.digitv.Channel as AppChannel
import com.appsventory.digiapps.digitv.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@SuppressLint("RestrictedApi")
object TvLauncherHelper {
    private const val TAG = "TvLauncherHelper"
    private const val PREFS_NAME = "tv_launcher_prefs"
    private const val CHANNEL_ALL_ID_PREF = "tv_launcher_channel_id" // Kembali ke key lama
    private const val CHANNEL_FAV_ID_PREF = "tv_launcher_channel_fav_id"

    /**
     * Memperbarui channel utama (All Channels).
     */
    /** Channels without a logo get the app's default poster instead of an empty (black) tile on the launcher. */
    private fun posterUri(context: Context, thumbnail: String): Uri =
        if (thumbnail.isBlank()) {
            Uri.parse("android.resource://${context.packageName}/${R.drawable.default_channel_poster}")
        } else {
            Uri.parse(thumbnail)
        }

    suspend fun updateHomeChannel(context: Context, channels: List<AppChannel>) {
        // Cleanup SEMUA channel yang mungkin tersisa dari eksperimen sebelumnya
        cleanupAllOrphanedChannels(context)

        syncChannel(
            context = context,
            prefKey = CHANNEL_ALL_ID_PREF,
            displayName = "Digi TV Channels",
            channels = channels.take(30)
        )
    }

    private fun cleanupAllOrphanedChannels(context: Context) {
        try {
            val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val allId = sharedPrefs.getLong(CHANNEL_ALL_ID_PREF, -1L)
            val favId = sharedPrefs.getLong(CHANNEL_FAV_ID_PREF, -1L)

            val cursor = context.contentResolver.query(
                TvContractCompat.Channels.CONTENT_URI,
                arrayOf(TvContractCompat.Channels._ID, TvContractCompat.Channels.COLUMN_DISPLAY_NAME),
                null, null, null
            )
            
            cursor?.use {
                val idIndex = it.getColumnIndex(TvContractCompat.Channels._ID)
                while (it.moveToNext()) {
                    val id = it.getLong(idIndex)
                    // Jika ID channel di sistem tidak ada di preferences kita, hapus.
                    if (id != allId && id != favId) {
                        context.contentResolver.delete(
                            TvContractCompat.buildChannelUri(id),
                            null, null
                        )
                        Log.d(TAG, "Deleted orphaned channel ID: $id")
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error cleaning up channels", e)
        }
    }

    /**
     * Memperbarui channel favorit (DigiTV Favorites).
     */
    suspend fun updateFavoritesChannel(context: Context, favoriteChannels: List<AppChannel>) {
        syncChannel(
            context = context,
            prefKey = CHANNEL_FAV_ID_PREF,
            displayName = "Favorite",
            channels = favoriteChannels
        )
    }

    private suspend fun syncChannel(
        context: Context,
        prefKey: String,
        displayName: String,
        channels: List<AppChannel>
    ) = withContext(Dispatchers.IO) {
        try {
            val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            var channelId = sharedPrefs.getLong(prefKey, -1L)

            // Validasi apakah channel masih ada di database sistem
            if (channelId != -1L) {
                val cursor = context.contentResolver.query(
                    TvContractCompat.buildChannelUri(channelId),
                    null, null, null, null
                )
                if (cursor == null || !cursor.moveToFirst()) {
                    channelId = -1L
                }
                cursor?.close()
            }

            // Jika belum ada, buat channel baru
            if (channelId == -1L) {
                val builder = Channel.Builder()
                builder.setType(TvContractCompat.Channels.TYPE_PREVIEW)
                    .setDisplayName(displayName)
                    .setAppLinkIntentUri(Uri.parse("digitv://home"))

                val channelUri = context.contentResolver.insert(
                    TvContractCompat.Channels.CONTENT_URI,
                    builder.build().toContentValues()
                )
                if (channelUri != null) {
                    channelId = ContentUris.parseId(channelUri)
                    sharedPrefs.edit().putLong(prefKey, channelId).apply()
                    TvContractCompat.requestChannelBrowsable(context, channelId)
                    
                    // Set Logo Aplikasi sebagai logo channel
                    val bitmap = drawableToBitmap(context, R.mipmap.ic_launcher)
                    if (bitmap != null) {
                        ChannelLogoUtils.storeChannelLogo(context, channelId, bitmap)
                    }
                }
            }

            // Update isi program dalam channel tersebut
            if (channelId != -1L) {
                // Hapus program lama untuk menghindari duplikasi/data basi
                context.contentResolver.delete(
                    TvContractCompat.buildPreviewProgramsUriForChannel(channelId),
                    null, null
                )

                // Masukkan program baru
                channels.forEach { ch ->
                    val program = PreviewProgram.Builder()
                        .setChannelId(channelId)
                        .setTitle(ch.name)
                        .setDescription(if (ch.isLive) "Live Stream" else ch.group)
                        .setPosterArtUri(posterUri(context, ch.thumbnail))
                        .setIntentUri(Uri.parse("digitv://play?id=${ch.id}"))
                        .setInternalProviderId(ch.id)
                        .setType(TvContractCompat.PreviewPrograms.TYPE_CHANNEL)
                        .setPosterArtAspectRatio(TvContractCompat.PreviewPrograms.ASPECT_RATIO_16_9)
                        .build()

                    context.contentResolver.insert(
                        TvContractCompat.PreviewPrograms.CONTENT_URI,
                        program.toContentValues()
                    )
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error syncing channel $displayName", e)
        }
    }

    /**
     * Menambahkan channel ke barisan "Play Next" (Watch Next).
     */
    suspend fun addToWatchNext(context: Context, ch: AppChannel) = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.delete(
                TvContractCompat.WatchNextPrograms.CONTENT_URI,
                "${TvContractCompat.WatchNextPrograms.COLUMN_INTERNAL_PROVIDER_ID} = ?",
                arrayOf(ch.id)
            )

            val program = WatchNextProgram.Builder()
                .setType(TvContractCompat.WatchNextPrograms.TYPE_MOVIE)
                .setWatchNextType(TvContractCompat.WatchNextPrograms.WATCH_NEXT_TYPE_CONTINUE)
                .setTitle(ch.name)
                .setDescription("Terakhir diputar")
                .setPosterArtUri(posterUri(context, ch.thumbnail))
                .setIntentUri(Uri.parse("digitv://play?id=${ch.id}"))
                .setInternalProviderId(ch.id)
                .setLastEngagementTimeUtcMillis(System.currentTimeMillis())
                .build()

            context.contentResolver.insert(
                TvContractCompat.WatchNextPrograms.CONTENT_URI,
                program.toContentValues()
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error adding to watch next", e)
        }
    }

    private fun drawableToBitmap(context: Context, drawableId: Int): Bitmap? {
        val drawable = ResourcesCompat.getDrawable(context.resources, drawableId, null)
        return (drawable as? BitmapDrawable)?.bitmap
    }
}
