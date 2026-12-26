package com.appsventory.digiapps.digitv.data

enum class SourceMode {
    EXTERNAL,
    INTERNAL;

    companion object {
        fun fromName(name: String?): SourceMode =
            entries.find { it.name.equals(name, ignoreCase = true) } ?: EXTERNAL
    }
}
