package com.aarya.tvlauncher.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class CaptionLang(val label: String, val target: String) {
    EN("English", "English"),
    TE("Telugu", "Telugu"),
    HI("Hindi", "Hindi"),
    TA("Tamil", "Tamil"),
    KN("Kannada", "Kannada"),
    ES("Spanish", "Spanish"),
    FR("French", "French"),
    BOTH("English + Telugu", "English + Telugu"),
}

enum class ThemeStyle(val label: String) {
    LIGHT("Light"),        // Google TV layout, light palette + dynamic aurora background
    SKY("Sky Blue"),       // Google TV layout, light-blue palette + blue aurora background
    DARK("Dark"),          // Google TV layout, dark palette
    CLASSIC("Classic Grid"); // Simple dark grid layout

    fun next(): ThemeStyle = entries[(ordinal + 1) % entries.size]
}

/** Persists pinned app component keys ("pkg/Activity") in SharedPreferences. */
class FavoritesStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    var favorites by mutableStateOf(load())
        private set

    var themeStyle by mutableStateOf(loadTheme())
        private set

    var captionLang by mutableStateOf(loadCaptionLang())
        private set

    fun setTheme(style: ThemeStyle) {
        themeStyle = style
        prefs.edit().putString(KEY_THEME, style.name).apply()
    }

    fun setCaptionLanguage(lang: CaptionLang) {
        captionLang = lang
        prefs.edit().putString(KEY_CAPTION_LANG, lang.name).apply()
    }

    fun isFavorite(componentKey: String): Boolean = componentKey in favorites

    fun toggle(componentKey: String) {
        favorites = if (componentKey in favorites) {
            favorites - componentKey
        } else {
            favorites + componentKey
        }
        save(favorites)
    }

    private fun load(): Set<String> =
        prefs.getStringSet(KEY_FAVORITES, emptySet())?.toSet().orEmpty()

    private fun loadTheme(): ThemeStyle =
        prefs.getString(KEY_THEME, null)
            ?.let { runCatching { ThemeStyle.valueOf(it) }.getOrNull() }
            ?: ThemeStyle.LIGHT

    private fun loadCaptionLang(): CaptionLang =
        prefs.getString(KEY_CAPTION_LANG, null)
            ?.let { runCatching { CaptionLang.valueOf(it) }.getOrNull() }
            ?: CaptionLang.EN

    private fun save(value: Set<String>) {
        prefs.edit().putStringSet(KEY_FAVORITES, value).apply()
    }

    private companion object {
        const val PREFS = "launcher_state"
        const val KEY_FAVORITES = "favorites"
        const val KEY_THEME = "theme"
        const val KEY_CAPTION_LANG = "caption_lang"
    }
}
