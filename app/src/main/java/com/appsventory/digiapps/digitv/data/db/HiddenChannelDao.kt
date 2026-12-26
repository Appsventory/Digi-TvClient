package com.appsventory.digiapps.digitv.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HiddenChannelDao {

    @Query("SELECT * FROM hidden_channels ORDER BY hiddenAt DESC")
    fun observeAll(): Flow<List<HiddenChannelEntity>>

    @Query("SELECT channelId FROM hidden_channels")
    fun observeAllIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: HiddenChannelEntity)

    @Query("DELETE FROM hidden_channels WHERE channelId = :channelId")
    suspend fun unhide(channelId: String)
}
