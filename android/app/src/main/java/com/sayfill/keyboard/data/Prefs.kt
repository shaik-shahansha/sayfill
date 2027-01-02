package com.sayfill.keyboard.data

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

class Prefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("sayfill_prefs", Context.MODE_PRIVATE)

    var selectedLocaleId: String?
        get() = sp.getString("selected_locale", null)
        set(value) {
            sp.edit().putString("selected_locale", value).apply()
        }

    /** Opt-in: when true, completed dictations are kept as local text notes (never audio). */
    var saveDictations: Boolean
        get() = sp.getBoolean("save_dictations", false)
        set(value) {
            sp.edit().putBoolean("save_dictations", value).apply()
        }

    /** Preferred keyboard panel when Sayfill opens: voice-first (default) or QWERTY. */
    var keyboardMode: String
        get() = sp.getString("keyboard_mode", KEYBOARD_MODE_VOICE) ?: KEYBOARD_MODE_VOICE
        set(value) {
            val normalized = if (value == KEYBOARD_MODE_QWERTY) KEYBOARD_MODE_QWERTY else KEYBOARD_MODE_VOICE
            sp.edit().putString("keyboard_mode", normalized).apply()
        }

    /** Theme preference for the companion app and keyboard: system (default), light or dark. */
    var themeMode: String
        get() = sp.getString("theme_mode", THEME_SYSTEM) ?: THEME_SYSTEM
        set(value) {
            val normalized = when (value) {
                THEME_LIGHT -> THEME_LIGHT
                THEME_DARK -> THEME_DARK
                else -> THEME_SYSTEM
            }
            sp.edit().putString("theme_mode", normalized).apply()
        }

    /** Automatically finish dictation after the speaker pauses for a few seconds. */
    var autoStopEnabled: Boolean
        get() = sp.getBoolean("auto_stop_enabled", true)
        set(value) {
            sp.edit().putBoolean("auto_stop_enabled", value).apply()
        }

    var autoStopSeconds: Int
        get() = sp.getInt("auto_stop_seconds", 3).coerceIn(2, 5)
        set(value) {
            sp.edit().putInt("auto_stop_seconds", value.coerceIn(2, 5)).apply()
        }

    fun autoStopPauseMs(): Long = if (autoStopEnabled) autoStopSeconds * 1000L else 0L

    companion object {
        const val KEYBOARD_MODE_VOICE = "voice"
        const val KEYBOARD_MODE_QWERTY = "qwerty"
        const val THEME_SYSTEM = "system"
        const val THEME_LIGHT = "light"
        const val THEME_DARK = "dark"

        fun resolveDark(context: Context, mode: String): Boolean = when (mode) {
            THEME_DARK -> true
            THEME_LIGHT -> false
            else -> (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        }
    }

    fun selectedLocale(catalog: ModelCatalog): LocaleSpec {
        val savedId = selectedLocaleId
        if (savedId != null) {
            catalog.locale(savedId)?.let { return it }
        }
        val system = Locale.getDefault()
        val tag = system.toLanguageTag()
        val exact = catalog.locales.firstOrNull { it.id.equals(tag, ignoreCase = true) }
        val base = system.language.lowercase(Locale.ROOT)
        val byLanguage = catalog.locales.firstOrNull { it.id.substringBefore('-').equals(base, ignoreCase = true) }
        return exact ?: byLanguage ?: catalog.locales.first()
    }
}
