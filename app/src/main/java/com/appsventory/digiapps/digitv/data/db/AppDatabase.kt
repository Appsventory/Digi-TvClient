package com.appsventory.digiapps.digitv.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class Converters {
    @TypeConverter
    fun fromType(type: SavedUrlType): String = type.name

    @TypeConverter
    fun toType(value: String): SavedUrlType = SavedUrlType.valueOf(value)
}

@Database(
    entities = [SavedUrlEntity::class, FavoriteChannelEntity::class, HiddenChannelEntity::class],
    version = 3,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun savedUrlDao(): SavedUrlDao
    abstract fun favoriteChannelDao(): FavoriteChannelDao
    abstract fun hiddenChannelDao(): HiddenChannelDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "digitv.db"
                )
                    // Belum ada rilis produksi yang beredar dgn tabel favorit,
                    // jadi aman fallbackToDestructiveMigration (drop & rebuild)
                    // buat versi 1->2 daripada nulis migration path manual.
                    .fallbackToDestructiveMigration()
                    .build().also { instance = it }
            }
        }
    }
}
