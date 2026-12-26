package com.kraftplay.openiptv.domain.usecase

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.kraftplay.openiptv.data.SettingsRepository
import com.kraftplay.openiptv.model.EpgSource
import com.kraftplay.openiptv.model.Playlist
import com.kraftplay.openiptv.model.isKitTvPlaylist
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.SecureRandom
import java.util.Base64 as JavaBase64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Handles serialization and deserialization for Wi-Fi, QR, and JSON backup transfers.
 */
class BackupTransferUseCase(
    private val context: Context,
    private val settingsRepository: SettingsRepository
) {
    private val jsonParser = Json { ignoreUnknownKeys = true; isLenient = true }

    data class BackupSnapshot(
        val playlists: List<Playlist>,
        val epgSources: List<EpgSource>,
        val favorites: Set<String>,
        val pinned: Set<String>,
        val locked: Map<String, String>,
        val lockedFolders: Map<String, String>,
        val hiddenChannels: Set<String>,
        val hiddenCategories: Set<String>,
        val customCategoryOrder: List<String>,
        val customChannelOrder: List<String>
    )

    fun exportFullJson(snapshot: BackupSnapshot, includeSecrets: Boolean = false): String {
        val resolver = context.contentResolver
        val portablePlaylists = snapshot.playlists
            .filterNot { isKitTvPlaylist(it.name, it.url, it.id) }
            .map { playlist ->
                val localBytes = runCatching {
                    when {
                        playlist.url.startsWith("content://", ignoreCase = true) ->
                            resolver.openInputStream(Uri.parse(playlist.url))?.use { it.readBytes() }
                        playlist.url.startsWith("/") -> File(playlist.url).takeIf { it.isFile }?.readBytes()
                        playlist.url.startsWith("file://", ignoreCase = true) ->
                            Uri.parse(playlist.url).path?.let { File(it).takeIf { file -> file.isFile }?.readBytes() }
                        else -> null
                    }
                }.getOrNull()
                val encoded = localBytes?.let { Base64.encodeToString(it, Base64.NO_WRAP) }
                if (encoded != null) playlist.copy(url = "data:text/plain;base64,$encoded") else playlist
            }

        val sensitiveKeys = setOf("parental_pin", "parental_pin_hash")
        val allPrefs = settingsRepository.allAsStrings().let { prefs ->
            if (includeSecrets) prefs else prefs.filterKeys { it !in sensitiveKeys }
        }
        val map = mapOf(
            "playlists" to Json.encodeToString(portablePlaylists),
            "epgSources" to Json.encodeToString(snapshot.epgSources),
            "favorites" to Json.encodeToString(snapshot.favorites),
            "pinned" to Json.encodeToString(snapshot.pinned),
            "locked" to Json.encodeToString(snapshot.locked),
            "lockedFolders" to Json.encodeToString(snapshot.lockedFolders),
            "hiddenChannels" to Json.encodeToString(snapshot.hiddenChannels),
            "hiddenCategories" to Json.encodeToString(snapshot.hiddenCategories),
            "customCategoryOrder" to Json.encodeToString(snapshot.customCategoryOrder),
            "customChannelOrder" to Json.encodeToString(snapshot.customChannelOrder),
            "appSettings" to Json.encodeToString(allPrefs)
        )
        return Json.encodeToString(map)
    }

    /** Compact shareable JSON tailored specifically for QR code size limits (< 2.5 KB). */
    fun exportCompactQrJson(playlists: List<Playlist>, epgSources: List<EpgSource>): String {
        val compactPlaylists = playlists
            .filterNot { isKitTvPlaylist(it.name, it.url, it.id) }
            .filterNot { it.url.startsWith("data:", ignoreCase = true) }
            .map { Playlist(id = it.id, name = it.name, url = it.url, isSelected = it.isSelected, enabled = it.enabled) }

        val compactEpg = epgSources.map { EpgSource(id = it.id, name = it.name, url = it.url, enabled = it.enabled) }

        val importantSettings = listOf(
            "user_agent", "ui_style", "font_size", "buffer_size",
            "theme", "custom_theme_json", "dark_theme", "force_landscape"
        ).mapNotNull { key -> settingsRepository.getStringOrNull(key)?.let { key to it } }.toMap()

        val map = mutableMapOf<String, String>()
        if (compactPlaylists.isNotEmpty()) map["playlists"] = Json.encodeToString(compactPlaylists)
        if (compactEpg.isNotEmpty()) map["epgSources"] = Json.encodeToString(compactEpg)
        if (importantSettings.isNotEmpty()) map["appSettings"] = Json.encodeToString(importantSettings)

        val fullMapJson = Json.encodeToString(map)
        return if (fullMapJson.length <= 2500) {
            fullMapJson
        } else {
            Json.encodeToString(
                mapOf(
                    "playlists" to Json.encodeToString(compactPlaylists.take(3)),
                    "epgSources" to Json.encodeToString(compactEpg.take(2))
                )
            )
        }
    }

    fun decodeImportedPlaylists(
        pJson: String,
        existing: List<Playlist>
    ): List<Playlist> {
        val imported: List<Playlist> = jsonParser.decodeFromString<List<Playlist>>(pJson)
            .filterNot { p -> isKitTvPlaylist(p.name, p.url, p.id) }
        val current = existing.toMutableList()
        val playlistDir = File(context.filesDir, "imported_playlists").apply { mkdirs() }
        val prefix = "data:text/plain;base64,"
        imported.forEach { newP ->
            val finalUrl = if (newP.url.startsWith(prefix, ignoreCase = true)) {
                val bytes = Base64.decode(newP.url.substring(prefix.length), Base64.DEFAULT)
                val safeName = newP.name.replace(Regex("[^A-Za-z0-9._-]"), "_").take(60).ifBlank { "playlist" }
                val target = File(playlistDir, "${newP.id.replace(Regex("[^A-Za-z0-9_-]"), "_")}-$safeName.m3u8")
                target.writeBytes(bytes)
                target.absolutePath
            } else {
                newP.url
            }

            val prepared = newP.copy(url = finalUrl, isSelected = false)
            val idx = current.indexOfFirst { it.url == finalUrl || (it.id == newP.id && it.id.isNotBlank()) }
            if (idx >= 0) current[idx] = prepared else current.add(prepared)
        }
        if (current.isNotEmpty() && current.none { it.isSelected }) {
            val active = current.firstOrNull { it.enabled } ?: current.first()
            val idx = current.indexOf(active)
            if (idx >= 0) current[idx] = active.copy(isSelected = true)
        }
        return current
    }

    companion object {
        private const val ENCRYPTED_PREFIX = "OPENIPTV_ENC_V1:"
        private const val PBKDF2_ITERATIONS = 10_000
        private const val GCM_TAG_BITS = 128

        fun isEncryptedBackup(payload: String): Boolean = payload.startsWith(ENCRYPTED_PREFIX)

        fun encryptBackup(jsonPayload: String, password: String): String {
            require(password.isNotEmpty()) { "Password must not be empty" }
            val random = SecureRandom()
            val salt = ByteArray(16).also { random.nextBytes(it) }
            val iv = ByteArray(12).also { random.nextBytes(it) }
            val key = deriveAesKey(password, salt)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            val encrypted = cipher.doFinal(jsonPayload.toByteArray(Charsets.UTF_8))
            val enc = JavaBase64.getEncoder()
            return "$ENCRYPTED_PREFIX${enc.encodeToString(salt)}:${enc.encodeToString(iv)}:${enc.encodeToString(encrypted)}"
        }

        fun decryptBackup(encryptedPayload: String, password: String): String {
            require(isEncryptedBackup(encryptedPayload)) { "Unsupported backup format" }
            val parts = encryptedPayload.removePrefix(ENCRYPTED_PREFIX).split(':')
            require(parts.size == 3) { "Malformed encrypted backup" }
            val dec = JavaBase64.getDecoder()
            val salt = dec.decode(parts[0])
            val iv = dec.decode(parts[1])
            val cipherBytes = dec.decode(parts[2])
            val key = deriveAesKey(password, salt)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            return String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        }

        private fun deriveAesKey(password: String, salt: ByteArray): SecretKeySpec {
            val spec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, 256)
            return try {
                val raw = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
                SecretKeySpec(raw, "AES")
            } finally {
                spec.clearPassword()
            }
        }
    }
}
