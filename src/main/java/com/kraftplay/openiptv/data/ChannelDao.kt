package com.kraftplay.openiptv.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

@Dao
interface ChannelDao {
    @Query("SELECT * FROM cached_channels ORDER BY position ASC")
    suspend fun getAll(): List<CachedChannelEntity>

    @Query("SELECT COUNT(*) FROM cached_channels")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(channels: List<CachedChannelEntity>)

    @Query("DELETE FROM cached_channels")
    suspend fun deleteAll()

    @Transaction
    suspend fun replaceAll(channels: List<CachedChannelEntity>) {
        deleteAll()
        if (channels.isNotEmpty()) {
            channels.chunked(500).forEach { chunk ->
                insertAll(chunk)
            }
        }
    }
}
