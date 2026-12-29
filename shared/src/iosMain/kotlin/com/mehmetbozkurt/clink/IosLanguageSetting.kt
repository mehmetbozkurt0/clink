package com.mehmetbozkurt.clink

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.mehmetbozkurt.clink.prefs.AppLanguage
import com.mehmetbozkurt.clink.prefs.LanguageSetting
import platform.Foundation.NSBundle
import platform.Foundation.NSUserDefaults

/**
 * The app's own language, in the place iOS keeps it: the app's `AppleLanguages`. Compose reads its language from there,
 * and the app's page in the iPhone's settings shows and changes the same choice.
 */
class IosLanguageSetting : LanguageSetting {
    /** The language on screen; [MainViewController] redraws the app when it changes. */
    var shown: AppLanguage by mutableStateOf(AppLanguage.DEFAULT)
        private set

    init {
        // Until something is chosen the app is in the default, whatever the phone is set to.
        val chosen = current()
        if (chosen == AppLanguage.SYSTEM) set(AppLanguage.DEFAULT) else shown = chosen
    }

    // Asked for by the app's own name: a plain read falls back to the phone's languages when the app has none.
    override fun current(): AppLanguage {
        val own = NSUserDefaults.standardUserDefaults.persistentDomainForName(NSBundle.mainBundle.bundleIdentifier.orEmpty())
        return AppLanguage.fromTag((own?.get(KEY) as? List<*>)?.firstOrNull() as? String)
    }

    override fun set(language: AppLanguage) {
        NSUserDefaults.standardUserDefaults.setObject(listOf(language.tag), KEY)
        shown = language
    }

    private companion object {
        const val KEY = "AppleLanguages"
    }
}
