package com.kraftplay.openiptv.domain.usecase

import com.kraftplay.openiptv.model.IptvChannel

class FilterChannelsUseCase {

    operator fun invoke(
        allChannels: List<IptvChannel>,
        activeCategory: String,
        searchQuery: String,
        recentChannels: List<IptvChannel>,
        hiddenChannels: Set<String>,
        customChannelOrder: List<String>
    ): List<IptvChannel> {
        val baseList = (if (activeCategory == "Recent") recentChannels else allChannels)
            .filterNot { hiddenChannels.contains(it.url) }

        val query = searchQuery.trim()
        val filtered = if (query.isEmpty() && activeCategory == "All") {
            baseList
        } else {
            baseList.filter { channel ->
                val matchesCategory = when (activeCategory) {
                    "All" -> true
                    "Favorites" -> channel.isFavorite
                    "Recent" -> true
                    "Audio" -> isAudioOrRadioChannel(channel)
                    else -> (channel.category ?: "") == activeCategory
                }
                val isAudioSearch = query.equals("аудио", true) || query.equals("audio", true) ||
                    query.equals("радио", true) || query.equals("radio", true)
                val matchesSearch = query.isEmpty() ||
                    channel.name.contains(query, ignoreCase = true) ||
                    (channel.category?.contains(query, ignoreCase = true) == true) ||
                    (isAudioSearch && isAudioOrRadioChannel(channel))
                matchesCategory && matchesSearch
            }
        }

        if (customChannelOrder.isEmpty()) {
            return filtered.sortedWith(
                compareByDescending<IptvChannel> { it.isPinned }
                    .thenByDescending { it.isFavorite }
            )
        }

        val orderMap = HashMap<String, Int>(customChannelOrder.size)
        customChannelOrder.forEachIndexed { i, url -> orderMap[url] = i }

        return filtered.sortedWith(
            compareByDescending<IptvChannel> { it.isPinned }
                .thenByDescending { it.isFavorite }
                .thenBy { orderMap[it.url] ?: Int.MAX_VALUE }
        )
    }

    companion object {
        private val AUDIO_EXT_REGEX = Regex("""\.(mp3|aac|ogg|opus|flac|wav|m4a)(\?.*)?$""", RegexOption.IGNORE_CASE)
        private val RADIO_WORD_REGEX = Regex("""(^|[\s/|_-])(radio|радио|audio|аудио|fm)($|[\s/|_-])""", RegexOption.IGNORE_CASE)

        fun isAudioOrRadioChannel(channel: IptvChannel): Boolean {
            if (AUDIO_EXT_REGEX.containsMatchIn(channel.url.trim())) return true
            val cat = channel.category.orEmpty()
            return RADIO_WORD_REGEX.containsMatchIn(channel.name) || RADIO_WORD_REGEX.containsMatchIn(cat)
        }
    }
}
