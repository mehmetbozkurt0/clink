package com.mehmetbozkurt.clink.prefs

/** The app's language choice in settings; [tag] is the language tag ("" = follow the phone). */
enum class AppLanguage(val tag: String) {
    SYSTEM(""),
    TURKISH("tr"),
    ENGLISH("en"),
    GERMAN("de"),
    ITALIAN("it"),
    FRENCH("fr"),
    ;

    companion object {
        /**
         * The languages settings offers, in the order it shows them (Mehmet, 2026-11-30). A new language joins this
         * list and nothing else changes: settings builds its choices from it, and [DEFAULT] is unaffected.
         *
         * [SYSTEM] is deliberately not here. Following the phone is the behaviour this replaced — a Turkish phone
         * opening a Turkish app — so it is a state the app may start from, never something anyone can pick.
         */
        val offered: List<AppLanguage> = listOf(ENGLISH, TURKISH, GERMAN, ITALIAN, FRENCH)

        /**
         * The language the app uses when nothing has been chosen. It has to be written in rather than assumed: on
         * Android 13+ an empty per-app locale list means *follow the phone*, and the translations are all in the app.
         */
        val DEFAULT: AppLanguage = ENGLISH

        /** The choice for a stored or system tag: only the language part counts ("tr-TR" is Turkish); anything else follows the phone. */
        fun fromTag(tag: String?): AppLanguage {
            val language = tag?.substringBefore('-')?.substringBefore('_')?.lowercase()
            if (language.isNullOrBlank()) return SYSTEM
            return entries.firstOrNull { it != SYSTEM && it.tag == language } ?: SYSTEM
        }
    }
}

/** Reads and changes the app's language; only the platform can do this (spec 2026-11-24-home-and-settings §5). */
interface LanguageSetting {
    fun current(): AppLanguage

    /** Applies [language] at once; the screen reloads in it. */
    fun set(language: AppLanguage)
}
