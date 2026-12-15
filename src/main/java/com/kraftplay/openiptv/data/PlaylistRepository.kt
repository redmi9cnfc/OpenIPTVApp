package com.kraftplay.openiptv.data

import android.content.Context
import android.net.Uri
import com.kraftplay.openiptv.model.EpgSource
import com.kraftplay.openiptv.model.Playlist
import com.kraftplay.openiptv.parser.M3uParser
import com.kraftplay.openiptv.ui.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.zip.GZIPInputStream

class PlaylistRepository(
    private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val client: OkHttpClient
) {
    val defaultPlaylists: List<Playlist> = listOf(
        Playlist(
            id = "kittv-default",
            name = "KitTV (Россия)",
            url = "https://ngrch.github.io/iptv/ru.m3u",
            isSelected = true,
            autoUpdateInterval = "On launch"
        ),
        Playlist(
            id = "dimonovich-tv",
            name = "Dimonovich (ТВ)",
            url = "https://raw.githubusercontent.com/Dimonovich/TV/refs/heads/Dimonovich/FREE/TV",
            isSelected = false,
            autoUpdateInterval = "On launch"
        ),
        Playlist(
            id = "dimonovich-films",
            name = "Dimonovich (Фильмы)",
            url = "https://raw.githubusercontent.com/Dimonovich/TV/refs/heads/Dimonovich/FREE/FILMS.m3u",
            isSelected = false,
            autoUpdateInterval = "On launch"
        ),
        Playlist(
            id = "dimonovich-radio",
            name = "Dimonovich (Радио)",
            url = "https://raw.githubusercontent.com/Dimonovich/TV/refs/heads/Dimonovich/FREE/RADIO.m3u",
            isSelected = false,
            autoUpdateInterval = "On launch"
        ),
        Playlist(
            id = "smolnp-main",
            name = "smolnp (Основной)",
            url = "https://raw.githubusercontent.com/smolnp/IPTVru/refs/heads/gh-pages/IPTVru.m3u",
            isSelected = false,
            autoUpdateInterval = "On launch"
        ),
        Playlist(
            id = "smolnp-stable",
            name = "smolnp (Стабильный)",
            url = "https://raw.githubusercontent.com/smolnp/IPTVru/refs/heads/gh-pages/IPTVstable.m3u8",
            isSelected = false,
            autoUpdateInterval = "On launch"
        ),
        Playlist(
            id = "smolnp-mir",
            name = "smolnp (Мировой)",
            url = "https://raw.githubusercontent.com/smolnp/IPTVru/refs/heads/gh-pages/IPTVmir.m3u8",
            isSelected = false,
            autoUpdateInterval = "On launch"
        ),
        Playlist(
            id = "ngrch-music",
            name = "ngrch (Музыка)",
            url = "https://ngrch.github.io/iptv/music.m3u",
            isSelected = false,
            autoUpdateInterval = "On launch"
        ),
        Playlist(
            id = "ngrch-cartoons",
            name = "ngrch (Мультфильмы)",
            url = "https://ngrch.github.io/iptv/cartoons.m3u",
            isSelected = false,
            autoUpdateInterval = "On launch"
        )
    )

    val defaultEpgSources: List<EpgSource> = listOf(
        EpgSource(
            id = "default-epg-1",
            name = "Основной EPG (epg.it999.ru)",
            url = "https://epg.it999.ru/epg2.xml.gz",
            enabled = true,
            autoUpdateInterval = "On launch"
        )
    )

    fun loadInitialPlaylists(): List<Playlist> {
        val loaded = loadPlaylists()
        val hasInit = settingsRepository.getBoolean("has_initialized_playlists", false)
        return if (!hasInit && loaded.isEmpty()) {
            settingsRepository.putBoolean("has_initialized_playlists", true)
            savePlaylists(defaultPlaylists)
            defaultPlaylists
        } else {
            if (settingsRepository.getStringOrNull("playlists_json").isNullOrBlank() && loaded.isNotEmpty()) {
                savePlaylists(loaded)
            }
            loaded
        }
    }

    fun loadPlaylists(): List<Playlist> =
        settingsRepository.getObject("playlists_json", emptyList())

    fun savePlaylists(playlists: List<Playlist>) {
        settingsRepository.putObject("playlists_json", playlists)
    }

    fun loadInitialEpgSources(): List<EpgSource> {
        val loaded = loadEpgSources()
        val hasInit = settingsRepository.getBoolean("has_initialized_epg_sources", false)
        return if (!hasInit && loaded.isEmpty()) {
            settingsRepository.putBoolean("has_initialized_epg_sources", true)
            saveEpgSources(defaultEpgSources)
            defaultEpgSources
        } else {
            loaded
        }
    }

    fun loadEpgSources(): List<EpgSource> =
        settingsRepository.getObject("epg_sources_json", emptyList())

    fun saveEpgSources(sources: List<EpgSource>) {
        settingsRepository.putObject("epg_sources_json", sources)
    }

    suspend fun fetchAndParsePlaylist(sourceUrl: String): M3uParser.ParseResult = withContext(Dispatchers.IO) {
        val source = sourceUrl.trim().removePrefix("\uFEFF")
        val bytes: ByteArray = when {
            source.startsWith("content://", ignoreCase = true) -> {
                val uri = Uri.parse(source)
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw IOException("Could not open the local file")
            }
            source.startsWith("file://", ignoreCase = true) || source.startsWith("/") -> {
                val path = if (source.startsWith("file://", ignoreCase = true)) {
                    Uri.parse(source).path ?: throw IOException("Invalid file path")
                } else {
                    source
                }
                File(path).inputStream().use { it.readBytes() }
            }
            source.startsWith("http://", ignoreCase = true) || source.startsWith("https://", ignoreCase = true) -> {
                val request = Request.Builder()
                    .url(source)
                    .header("User-Agent", "VLC/3.0.20 LibVLC/3.0.20")
                    .header("Accept", "*/*")
                    .header("Connection", "keep-alive")
                    .get()
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IOException(tr("Сервер вернул HTTP {0}", response.code))
                    }
                    val body = response.body ?: throw IOException("The server returned an empty response")
                    body.bytes()
                }
            }
            else -> throw IOException("The URL must start with http:// or https://")
        }

        if (bytes.isEmpty()) throw IOException("The playlist file is empty")
        val result = parseBytes(bytes)
        if (result.channels.isEmpty()) {
            val sample = bytes.toString(Charsets.UTF_8).take(120).trim()
            val message = if (sample.contains("<html", true) || sample.contains("<!doctype", true)) {
                "The server returned an HTML page instead of a playlist. Check the direct M3U link."
            } else {
                "No channels found. Supported formats are M3U/M3U8 and TXT files containing stream URLs."
            }
            throw IOException(message)
        }
        result
    }

    data class ImportedPlaylistFile(
        val localFile: File,
        val parseResult: M3uParser.ParseResult
    )

    suspend fun importLocalPlaylistFile(uri: Uri, fileName: String): ImportedPlaylistFile = withContext(Dispatchers.IO) {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IOException("Could not open the selected file. Please select it again using the system file picker.")
        if (bytes.isEmpty()) throw IOException("The selected file is empty")
        val playlistDir = File(context.filesDir, "imported_playlists").apply { mkdirs() }
        val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_").take(80).ifBlank { "playlist.m3u" }
        val localFile = File(playlistDir, "${UUID.randomUUID()}-$safeName")
        localFile.writeBytes(bytes)
        val parseResult = parseBytes(bytes)
        if (parseResult.channels.isEmpty()) {
            throw IOException("No channel URLs found. For TXT files, put one stream URL on each line.")
        }
        ImportedPlaylistFile(localFile, parseResult)
    }

    private fun parseBytes(bytes: ByteArray): M3uParser.ParseResult {
        val rawStream = ByteArrayInputStream(bytes)
        rawStream.mark(4)
        val b1 = rawStream.read()
        val b2 = rawStream.read()
        rawStream.reset()
        val input = if (b1 == 0x1f && b2 == 0x8b) GZIPInputStream(rawStream) else rawStream
        return input.use { M3uParser.parseWithEpg(it) }
    }

    companion object {
        fun shouldUpdate(
            enabled: Boolean,
            lastUpdatedTime: Long,
            autoUpdateInterval: String,
            isAppLaunch: Boolean = false,
            now: Long = System.currentTimeMillis()
        ): Boolean {
            if (!enabled) return false
            if (lastUpdatedTime == 0L) return true
            val elapsed = now - lastUpdatedTime
            return when (autoUpdateInterval) {
                "On launch" -> isAppLaunch
                "15 min" -> elapsed >= 15 * 60 * 1000L
                "30 min" -> elapsed >= 30 * 60 * 1000L
                "1 hour" -> elapsed >= 60 * 60 * 1000L
                "12 hours" -> elapsed >= 12 * 60 * 60 * 1000L
                "24 hours", "1 day" -> elapsed >= 24 * 60 * 60 * 1000L
                "2 days" -> elapsed >= 2 * 24 * 60 * 60 * 1000L
                "7 days" -> elapsed >= 7 * 24 * 60 * 60 * 1000L
                "Off", "Disabled", "Никогда" -> false
                else -> false
            }
        }
    }
}
