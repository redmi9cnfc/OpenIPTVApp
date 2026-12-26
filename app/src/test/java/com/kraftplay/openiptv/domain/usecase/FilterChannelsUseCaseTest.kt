package com.kraftplay.openiptv.domain.usecase

import com.kraftplay.openiptv.model.IptvChannel
import org.junit.Assert.assertEquals
import org.junit.Test

class FilterChannelsUseCaseTest {

    private val useCase = FilterChannelsUseCase()

    private val channels = listOf(
        IptvChannel(name = "Alpha", url = "http://1", category = "News", isFavorite = false, isPinned = false),
        IptvChannel(name = "Beta", url = "http://2", category = "News", isFavorite = true, isPinned = false),
        IptvChannel(name = "Gamma", url = "http://3", category = "Sports", isFavorite = false, isPinned = true),
        IptvChannel(name = "Hidden", url = "http://4", category = "News", isFavorite = true, isPinned = true)
    )

    @Test
    fun invoke_filtersHiddenAndOrdersPinnedThenFavoriteThenCustom() {
        val result = useCase(
            allChannels = channels,
            activeCategory = "All",
            searchQuery = "",
            recentChannels = emptyList(),
            hiddenChannels = setOf("http://4"),
            customChannelOrder = listOf("http://1", "http://2", "http://3")
        )

        assertEquals(listOf("http://3", "http://2", "http://1"), result.map { it.url })
    }

    @Test
    fun invoke_filtersByCategoryAndSearchQuery() {
        val result = useCase(
            allChannels = channels,
            activeCategory = "News",
            searchQuery = "bet",
            recentChannels = emptyList(),
            hiddenChannels = emptySet(),
            customChannelOrder = emptyList()
        )

        assertEquals(listOf("Beta"), result.map { it.name })
    }
}
