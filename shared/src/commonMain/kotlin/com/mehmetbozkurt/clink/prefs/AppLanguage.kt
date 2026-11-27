package com.mehmetbozkurt.clink.prefs

/** The app's language choice in settings; [tag] is the language tag ("" = follow the phone). */
enum class AppLanguage(val tag: String) {
    SYSTEM(""),
    TURKISH("tr"),
    ENGLISH("en"),
    ;

    companion object {
        /**
         * The languages the app offers. Turkish is fully translated and stays in the app, but it is not offered for
         * now (Mehmet, 2026-11-27): the first release is English only.
         *
         * **To offer Turkish again, put this list back to `listOf(SYSTEM, TURKISH, ENGLISH)`.** Nothing else has to
         * change: settings builds its choices from this list, and [pinned] stops forcing a language on its own.
         */
        val offered: List<AppLanguage> = listOf(ENGLISH)

        /**
         * The single language the app is held in while [offered] leaves nothing to choose. Without this the phone's
         * own language would still come through, because the translations are all still in the app. Null as soon as
         * there is a real choice again, and then nobody is forced into anything.
         */
        val pinned: AppLanguage? = pinnedIn(offered)

        /** The language a list of [offered] ones leaves no choice about, or null when there is something to pick. */
        fun pinnedIn(offered: List<AppLanguage>): AppLanguage? = offered.singleOrNull()?.takeIf { it != SYSTEM }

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
