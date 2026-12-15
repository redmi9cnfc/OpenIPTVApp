package com.kraftplay.openiptv.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.kraftplay.openiptv.model.IptvChannel

@Entity(
    tableName = "cached_channels",
    indices = [
        Index(value = ["position"]),
        Index(value = ["category"])
    ]
)
data class CachedChannelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val position: Int,
    val name: String,
    val url: String,
    val logoUrl: String? = null,
    val category: String? = null,
    val epgId: String? = null,
    val tvgName: String? = null,
    val catchup: String? = null,
    val catchupSource: String? = null,
    val catchupDays: Int? = null,
    val customOrder: Int = 0
) {
    fun toModel(): IptvChannel = IptvChannel(
        name = name,
        url = url,
        logoUrl = logoUrl,
        category = category,
        epgId = epgId,
        tvgName = tvgName,
        catchup = catchup,
        catchupSource = catchupSource,
        catchupDays = catchupDays,
        customOrder = customOrder
    )

    companion object {
        fun fromModel(channel: IptvChannel, position: Int): CachedChannelEntity = CachedChannelEntity(
            position = position,
            name = channel.name,
            url = channel.url,
            logoUrl = channel.logoUrl,
            category = channel.category,
            epgId = channel.epgId,
            tvgName = channel.tvgName,
            catchup = channel.catchup,
            catchupSource = channel.catchupSource,
            catchupDays = channel.catchupDays,
            customOrder = channel.customOrder
        )
    }
}
