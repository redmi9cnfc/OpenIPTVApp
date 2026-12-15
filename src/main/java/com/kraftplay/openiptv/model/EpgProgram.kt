package com.kraftplay.openiptv.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.Date
import java.util.Locale

@Entity(
    tableName = "epg_programs",
    indices = [
        Index(value = ["channelIdLower", "startTime", "endTime"]),
        Index(value = ["sourceUrlLower"]),
        Index(value = ["endTime", "startTime"])
    ]
)
data class EpgProgram(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val channelId: String,
    val title: String,
    val startTime: Long, // Using Long for Room
    val endTime: Long,
    val description: String? = null,
    val category: String? = null,
    val iconUrl: String? = null,
    val sourceUrl: String? = null,
    val channelIdLower: String = channelId.lowercase(Locale.ROOT).trim(),
    val titleLower: String = title.lowercase(Locale.ROOT),
    val sourceUrlLower: String? = sourceUrl?.lowercase(Locale.ROOT)
) {
    // Helper to get Date objects if needed
    val start: Date get() = Date(startTime)
    val stop: Date get() = Date(endTime)
}
