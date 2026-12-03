package com.adlen.sonora.app.data

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import java.util.Locale

/** The app's own language (per-app locale), independent of the phone's. */
object AppLanguage {
    /** Follow the phone. */
    const val SYSTEM = ""

    /**
     * Languages the app is actually translated into (a `sonora_strings.xml` with the screens'
     * strings), plus English. Offering the other locales only gave an English app under a
     * translated name.
     */
    val AVAILABLE: List<String> = listOf(SYSTEM, "en", "de", "el", "es", "fr", "it", "pl", "pt", "pt-BR", "pt-PT", "ru", "zh")
        .sortedBy { nativeName(it).lowercase() }

    fun current(context: Context): String =
        AppCompatDelegate.getApplicationLocales().takeIf { !it.isEmpty }?.get(0)?.toLanguageTag() ?: SYSTEM

    fun apply(context: Context, tag: String) {
        AppCompatDelegate.setApplicationLocales(
            if (tag == SYSTEM) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag)
        )
    }

    /** The language's name in itself ("Français", "Deutsch"…). */
    fun nativeName(tag: String): String {
        val locale = Locale.forLanguageTag(tag)
        return locale.getDisplayName(locale).replaceFirstChar { it.titlecase(locale) }
    }
}
