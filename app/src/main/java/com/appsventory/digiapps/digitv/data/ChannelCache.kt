package com.appsventory.digiapps.digitv.data

import android.content.Context
import com.appsventory.digiapps.digitv.Channel
import com.appsventory.digiapps.digitv.ChannelSource
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Daftar channel terakhir yang berhasil dimuat, agar beranda langsung tampil saat aplikasi dibuka. */
object ChannelCache {
    // noBackupFilesDir: privat dan tidak ikut backup, karena berisi URL stream
    private fun file(context: Context) = File(context.noBackupFilesDir, "channels.json")

    @Synchronized
    fun load(context: Context, key: String): List<Channel> = runCatching {
        val root = JSONObject(file(context).readText())
        if (root.getString("key") != key) return@runCatching emptyList<Channel>()
        root.getJSONArray("channels").objects().map { o ->
            Channel(
                id = o.getString("id"), name = o.getString("name"), thumbnail = o.getString("thumbnail"),
                streamUrl = o.getString("streamUrl"), isLive = o.getBoolean("isLive"), group = o.getString("group"),
                tvgId = o.getString("tvgId"), tvgName = o.getString("tvgName"), sourceKey = o.getString("sourceKey"),
                sources = o.getJSONArray("sources").objects().map { s ->
                    ChannelSource(s.getString("sourceKey"), s.getString("label"), s.getString("streamUrl"), s.getInt("priority"))
                }
            )
        }
    }.getOrDefault(emptyList())

    @Synchronized
    fun save(context: Context, key: String, channels: List<Channel>) {
        runCatching {
            val list = JSONArray()
            channels.forEach { c ->
                val sources = JSONArray()
                c.sources.forEach {
                    sources.put(JSONObject().put("sourceKey", it.sourceKey).put("label", it.label)
                        .put("streamUrl", it.streamUrl).put("priority", it.priority))
                }
                list.put(JSONObject().put("id", c.id).put("name", c.name).put("thumbnail", c.thumbnail)
                    .put("streamUrl", c.streamUrl).put("isLive", c.isLive).put("group", c.group)
                    .put("tvgId", c.tvgId).put("tvgName", c.tvgName).put("sourceKey", c.sourceKey).put("sources", sources))
            }
            file(context).writeText(JSONObject().put("key", key).put("channels", list).toString())
        }
    }

    fun lastModified(context: Context) = file(context).lastModified()

    @Synchronized
    fun clear(context: Context) { file(context).delete() }

    private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }
}
