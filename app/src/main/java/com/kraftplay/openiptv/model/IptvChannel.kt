package com.kraftplay.openiptv.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Immutable
@Serializable
data class IptvChannel(
    val name: String,
    val url: String,
    val logoUrl: String? = null,
    val category: String? = null,
    val epgId: String? = null,
    val tvgName: String? = null,
    val catchup: String? = null,
    val catchupSource: String? = null,
    val catchupDays: Int? = null,
    val isFavorite: Boolean = false,
    val isLocked: Boolean = false,
    val isPinned: Boolean = false,
    val customOrder: Int = 0
)
