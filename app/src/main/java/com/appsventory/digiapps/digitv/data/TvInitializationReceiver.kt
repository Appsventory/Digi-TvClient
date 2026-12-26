package com.appsventory.digiapps.digitv.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.tv.TvContract
import android.util.Log
import com.appsventory.digiapps.digitv.data.db.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class TvInitializationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == TvContract.ACTION_INITIALIZE_PROGRAMS) {
            Log.d("TvInitReceiver", "Initializing programs for TV launcher")
            val prefs = PlaylistPreferences(context)
            val db = AppDatabase.get(context)
            val scope = CoroutineScope(Dispatchers.IO)
            
            scope.launch {
                try {
                    val url = prefs.lastUrl.first()
                    if (url.isNotBlank()) {
                        val channels = M3uParser.parseFromUrl(url)
                        if (channels.isNotEmpty()) {
                            // Update channel utama
                            TvLauncherHelper.updateHomeChannel(context, channels)
                            
                            // Update channel favorit
                            val favIds = db.favoriteChannelDao().observeAllIds().first()
                            val favChannels = channels.filter { it.id in favIds }
                            if (favChannels.isNotEmpty()) {
                                TvLauncherHelper.updateFavoritesChannel(context, favChannels)
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.e("TvInitReceiver", "Error in background initialization", e)
                }
            }
        }
    }
}
