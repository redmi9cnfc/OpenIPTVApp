package com.kraftplay.openiptv.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.kraftplay.openiptv.model.EpgProgram
import kotlinx.coroutines.flow.Flow

@Dao
interface EpgDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(programs: List<EpgProgram>)

    @Query("DELETE FROM epg_programs")
    suspend fun deleteAll()

    @Query("DELETE FROM epg_programs WHERE sourceUrlLower = :sourceUrlLower")
    suspend fun deleteBySourceUrlLower(sourceUrlLower: String)

    @Query("DELETE FROM epg_programs WHERE sourceUrl = :sourceUrl OR sourceUrlLower = LOWER(:sourceUrl)")
    suspend fun deleteBySourceUrl(sourceUrl: String)

    @Query("DELETE FROM epg_programs WHERE sourceUrlLower IS NULL OR sourceUrlLower NOT IN (:activeSourcesLower)")
    suspend fun deleteOrphanedSources(activeSourcesLower: List<String>)

    @Query("DELETE FROM epg_programs WHERE channelIdLower IN (:channelIdsLower)")
    suspend fun deleteByChannelIds(channelIdsLower: List<String>)

    @Query("SELECT COUNT(*) FROM epg_programs")
    suspend fun getProgramCount(): Int

    @Query("DELETE FROM epg_programs WHERE endTime < :cutoffTime OR startTime > :futureLimit")
    suspend fun pruneWindow(cutoffTime: Long, futureLimit: Long)

    @Query("DELETE FROM epg_programs WHERE endTime < :cutoffTime")
    suspend fun deleteExpired(cutoffTime: Long)

    @Query("SELECT * FROM epg_programs WHERE endTime > (:now - 1209600000) AND startTime < (:now + 1209600000) ORDER BY startTime ASC")
    suspend fun getAllValidPrograms(now: Long): List<EpgProgram>

    @Query(
        "SELECT * FROM epg_programs " +
            "WHERE endTime > (:now - :pastMs) AND startTime < (:now + :futureMs) " +
            "ORDER BY startTime ASC"
    )
    suspend fun getProgramsInWindow(now: Long, pastMs: Long, futureMs: Long): List<EpgProgram>

    @Query(
        "SELECT * FROM epg_programs " +
            "WHERE channelIdLower IN (:channelIdsLower) " +
            "AND endTime > (:now - :pastMs) AND startTime < (:now + :futureMs) " +
            "ORDER BY startTime ASC"
    )
    suspend fun getProgramsForChannelIdsInWindow(
        channelIdsLower: List<String>,
        now: Long,
        pastMs: Long,
        futureMs: Long
    ): List<EpgProgram>

    @Query("SELECT * FROM epg_programs WHERE channelIdLower = :channelIdLower AND endTime > :now ORDER BY startTime ASC")
    fun getUpcomingPrograms(channelIdLower: String, now: Long): Flow<List<EpgProgram>>

    @Query("SELECT * FROM epg_programs WHERE channelIdLower = :channelIdLower AND startTime <= :now AND endTime > :now LIMIT 1")
    suspend fun getCurrentProgram(channelIdLower: String, now: Long): EpgProgram?

    @Query("SELECT * FROM epg_programs WHERE channelIdLower = :channelIdLower AND startTime > :now ORDER BY startTime ASC LIMIT 1")
    suspend fun getNextProgram(channelIdLower: String, now: Long): EpgProgram?

    @Query(
        "SELECT * FROM epg_programs " +
            "WHERE (titleLower LIKE '%' || :queryLower || '%' OR LOWER(COALESCE(description, '')) LIKE '%' || :queryLower || '%') " +
            "AND endTime > (:now - 2592000000) " +
            "ORDER BY startTime ASC LIMIT 300"
    )
    suspend fun searchPrograms(queryLower: String, now: Long): List<EpgProgram>
}
