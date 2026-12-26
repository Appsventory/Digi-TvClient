package com.appsventory.digiapps.digitv

data class Channel(
    val id: String,
    val name: String,
    val thumbnail: String = "",
    val streamUrl: String = "",
    val isLive: Boolean = true,
    val group: String = "",
    val tvgId: String = "",
    val tvgName: String = "",
    val sourceKey: String = "",
    val sources: List<ChannelSource> = emptyList()
)

data class ChannelSource(
    val sourceKey: String,
    val label: String,
    val streamUrl: String,
    val priority: Int
)