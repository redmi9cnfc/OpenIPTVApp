package com.kraftplay.openiptv.util

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.kraftplay.openiptv.ui.I18n


object AppLocaleHelper {
    fun applyLanguage(languageTag: String) {
        I18n.apply(languageTag)
        val locales = when (languageTag.lowercase()) {
            "system", "" -> LocaleListCompat.getEmptyLocaleList()
            else -> LocaleListCompat.forLanguageTags(languageTag)
        }
        runCatching {
            AppCompatDelegate.setApplicationLocales(locales)
        }.onFailure {
            AppLogger.w("AppLocaleHelper", "Failed to apply AppCompatDelegate locales for '$languageTag'", it)
        }
    }
}
