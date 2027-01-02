package com.kraftplay.openiptv.data

import android.content.SharedPreferences
import com.kraftplay.openiptv.util.AppLogger
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class SettingsRepository(@PublishedApi internal val prefs: SharedPreferences) {

    @PublishedApi
    internal val json = Json { ignoreUnknownKeys = true; prettyPrint = false }

    fun getString(key: String, default: String): String = prefs.getString(key, default) ?: default
    fun getStringOrNull(key: String): String? = prefs.getString(key, null)
    fun getBoolean(key: String, default: Boolean): Boolean = prefs.getBoolean(key, default)
    fun getFloat(key: String, default: Float): Float = prefs.getFloat(key, default)
    fun getInt(key: String, default: Int): Int = prefs.getInt(key, default)
    fun getStringSet(key: String, default: Set<String> = emptySet()): Set<String> =
        prefs.getStringSet(key, default)?.toSet() ?: default

    fun putString(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }

    fun putBoolean(key: String, value: Boolean) {
        prefs.edit().putBoolean(key, value).apply()
    }

    fun putFloat(key: String, value: Float) {
        prefs.edit().putFloat(key, value).apply()
    }

    fun putInt(key: String, value: Int) {
        prefs.edit().putInt(key, value).apply()
    }

    fun putStringSet(key: String, value: Set<String>) {
        prefs.edit().putStringSet(key, value).apply()
    }

    fun remove(key: String) {
        prefs.edit().remove(key).apply()
    }

    fun allAsStrings(): Map<String, String> =
        prefs.all.mapValues { it.value?.toString().orEmpty() }

    fun applyImportedSettings(settingsMap: Map<String, String>) {
        val editor = prefs.edit()
        settingsMap.forEach { (k, v) ->
            when {
                v == "true" || v == "false" -> editor.putBoolean(k, v.toBoolean())
                v.toIntOrNull() != null -> editor.putInt(k, v.toInt())
                v.toFloatOrNull() != null -> editor.putFloat(k, v.toFloat())
                else -> editor.putString(k, v)
            }
        }
        editor.apply()
    }

    inline fun <reified T> getObject(key: String, default: T): T {
        val raw = prefs.getString(key, null) ?: return default
        return try {
            json.decodeFromString(raw)
        } catch (e: Exception) {
            AppLogger.w("SettingsRepository", "Failed to decode key=$key", e)
            default
        }
    }

    inline fun <reified T> putObject(key: String, value: T) {
        try {
            val encoded = json.encodeToString(value)
            prefs.edit().putString(key, encoded).apply()
        } catch (e: Exception) {
            AppLogger.e("SettingsRepository", "Failed to encode key=$key", e)
        }
    }

    fun clearAll() {
        prefs.edit().clear().apply()
    }
}
