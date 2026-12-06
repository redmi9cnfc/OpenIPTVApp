package com.kraftplay.openiptv.model

import kotlinx.serialization.Serializable

@Serializable
data class Playlist(
    val id: String,
    val name: String,
    val url: String,
    val isSelected: Boolean = false,
    val channelCount: Int = 0,
    val enabled: Boolean = true,
    val password: String? = null,
    val autoUpdateInterval: String = "On launch",
    val lastUpdatedTime: Long = 0L,
    val playlistType: String = "M3U",
    val xtreamServer: String? = null,
    val xtreamUsername: String? = null,
    val xtreamPassword: String? = null,
    val xtreamOutput: String? = "ts",
    val userAgent: String? = null
)

fun isKitTvPlaylist(name: String, url: String, id: String = ""): Boolean {
    return id == "kittv-default" ||
           name.contains("KitTV", ignoreCase = true) ||
           name.contains("kItTv", ignoreCase = true) ||
           url.contains("KitTV", ignoreCase = true) ||
           url.contains("kItTv", ignoreCase = true)
}

fun buildXtreamM3uUrl(server: String, username: String, pass: String, output: String = "ts"): String {
    val cleanServer = server.trim().trimEnd('/')
    val baseUrl = if (cleanServer.startsWith("http://", ignoreCase = true) || cleanServer.startsWith("https://", ignoreCase = true)) cleanServer else "http://$cleanServer"
    val outFormat = if (output.trim().lowercase() == "m3u8") "m3u8" else "ts"
    return "$baseUrl/get.php?username=${username.trim()}&password=${pass.trim()}&type=m3u_plus&output=$outFormat"
}
