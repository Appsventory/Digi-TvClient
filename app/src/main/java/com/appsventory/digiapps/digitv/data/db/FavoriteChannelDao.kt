package com.appsventory.digiapps.digitv.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteChannelDao {

    @Query("SELECT * FROM favorite_channels ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<FavoriteChannelEntity>>

    @Query("SELECT channelId FROM favorite_channels")
    fun observeAllIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: FavoriteChannelEntity)

    @Query("DELETE FROM favorite_channels WHERE channelId = :channelId")
    suspend fun deleteById(channelId: String)

    @Delete
    suspend fun delete(entity: FavoriteChannelEntity)
}
