package com.appsventory.digiapps.digitv.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedUrlDao {

    @Query("SELECT * FROM saved_urls WHERE type = :type ORDER BY lastUsedAt DESC")
    fun observeByType(type: SavedUrlType): Flow<List<SavedUrlEntity>>

    @Query("SELECT * FROM saved_urls WHERE type = :type AND url = :url LIMIT 1")
    suspend fun findByUrl(type: SavedUrlType, url: String): SavedUrlEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: SavedUrlEntity): Long

    @Query("UPDATE saved_urls SET lastUsedAt = :timestamp WHERE id = :id")
    suspend fun touchLastUsed(id: Long, timestamp: Long = System.currentTimeMillis())

    @Delete
    suspend fun delete(entity: SavedUrlEntity)

    /**
     * Dipanggil tiap kali user pilih/simpan URL: kalau URL itu sudah pernah
     * ada, cukup update lastUsedAt (biar naik ke atas daftar) — jangan bikin
     * duplikat entry buat URL yang sama.
     */
    suspend fun upsertAndTouch(type: SavedUrlType, url: String, label: String = "") {
        val existing = findByUrl(type, url)
        if (existing != null) {
            touchLastUsed(existing.id)
        } else {
            insert(SavedUrlEntity(type = type, url = url, label = label))
        }
    }
}
