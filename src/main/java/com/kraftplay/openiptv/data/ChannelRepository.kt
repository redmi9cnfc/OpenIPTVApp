package com.kraftplay.openiptv.data

import android.content.Context
import com.kraftplay.openiptv.model.IptvChannel
import com.kraftplay.openiptv.util.AppLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File

class ChannelRepository(
    private val context: Context,
    private val channelDao: ChannelDao,
    private val settingsRepository: SettingsRepository
) {
    private val legacyCacheFile: File
        get() = File(context.cacheDir, "channels_cache.json")

    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Loads cached channels from Room on [Dispatchers.IO].
     * Migrates any legacy `channels_cache.json` once and removes the old JSON file.
     */
    suspend fun loadCachedChannels(): List<IptvChannel> = withContext(Dispatchers.IO) {
        try {
            val fromDb = channelDao.getAll()
            if (fromDb.isNotEmpty()) {
                return@withContext fromDb.map { it.toModel() }
            }
            val legacy = legacyCacheFile
            if (legacy.exists()) {
                val parsed: List<IptvChannel> = runCatching {
                    json.decodeFromString<List<IptvChannel>>(legacy.readText())
                }.getOrDefault(emptyList())
                if (parsed.isNotEmpty()) {
                    saveCachedChannels(parsed)
                }
                runCatching { legacy.delete() }
                return@withContext parsed
            }
            emptyList()
        } catch (e: Exception) {
            AppLogger.e("ChannelRepository", "Failed to load cached channels", e)
            emptyList()
        }
    }

    suspend fun saveCachedChannels(channels: List<IptvChannel>) = withContext(Dispatchers.IO) {
        try {
            val entities = channels.mapIndexed { idx, channel ->
                CachedChannelEntity.fromModel(channel, idx)
            }
            channelDao.replaceAll(entities)
            if (legacyCacheFile.exists()) {
                runCatching { legacyCacheFile.delete() }
            }
        } catch (e: Exception) {
            AppLogger.e("ChannelRepository", "Failed to save cached channels to Room", e)
        }
    }

    suspend fun clearChannelCache() = withContext(Dispatchers.IO) {
        runCatching { channelDao.deleteAll() }
            .onFailure { AppLogger.e("ChannelRepository", "Failed to clear cached_channels", it) }
        if (legacyCacheFile.exists()) {
            runCatching { legacyCacheFile.delete() }
        }
    }

    fun loadFavorites(): Set<String> = settingsRepository.getStringSet("favorites")
    fun saveFavorites(favorites: Set<String>) = settingsRepository.putStringSet("favorites", favorites)

    fun loadPinned(): Set<String> = settingsRepository.getStringSet("pinned_channels")
    fun savePinned(pinned: Set<String>) = settingsRepository.putStringSet("pinned_channels", pinned)

    fun loadHiddenChannels(): Set<String> = settingsRepository.getStringSet("hidden_channels")
    fun saveHiddenChannels(hidden: Set<String>) = settingsRepository.putStringSet("hidden_channels", hidden)

    fun loadHiddenCategories(): Set<String> = settingsRepository.getStringSet("hidden_categories")
    fun saveHiddenCategories(hidden: Set<String>) = settingsRepository.putStringSet("hidden_categories", hidden)

    fun loadLockedChannels(): Map<String, String> =
        settingsRepository.getObject("locked_passwords_json", emptyMap())
    fun saveLockedChannels(locked: Map<String, String>) =
        settingsRepository.putObject("locked_passwords_json", locked)

    fun loadLockedFolders(): Map<String, String> =
        settingsRepository.getObject("locked_folders_json", emptyMap())
    fun saveLockedFolders(locked: Map<String, String>) =
        settingsRepository.putObject("locked_folders_json", locked)

    fun loadRecentChannels(): List<IptvChannel> =
        settingsRepository.getObject("recent_channels_json", emptyList())
    fun saveRecentChannels(recent: List<IptvChannel>) =
        settingsRepository.putObject("recent_channels_json", recent)

    fun loadChannelViewingTimes(): Map<String, Long> =
        settingsRepository.getObject("channel_viewing_times", emptyMap())
    fun saveChannelViewingTimes(times: Map<String, Long>) =
        settingsRepository.putObject("channel_viewing_times", times)

    fun loadCustomCategoryOrder(): List<String> =
        settingsRepository.getObject("custom_category_order_json", emptyList())
    fun saveCustomCategoryOrder(order: List<String>) =
        settingsRepository.putObject("custom_category_order_json", order)

    fun loadCustomChannelOrder(): List<String> =
        settingsRepository.getObject("custom_channel_order_json", emptyList())
    fun saveCustomChannelOrder(order: List<String>) =
        settingsRepository.putObject("custom_channel_order_json", order)
}
