package com.mehmetbozkurt.clink

import androidx.compose.ui.window.ComposeUIViewController
import com.mehmetbozkurt.clink.account.GoogleIdToken
import com.mehmetbozkurt.clink.content.ContentCache
import com.mehmetbozkurt.clink.prefs.AppLanguage
import com.mehmetbozkurt.clink.prefs.LanguageSetting
import com.mehmetbozkurt.clink.prefs.LocalStore
import platform.UIKit.UIViewController

/** The whole app as one view controller, shown by iosApp. Firebase must be configured before this is called. */
fun MainViewController(): UIViewController {
    val platform = iosPlatform()
    return ComposeUIViewController { App(platform) }
}

/** Placeholders for now: the plan's Tasks 2, 3 and 6 (2026-12-29-ios-app) replace them with the real ones. */
private fun iosPlatform() = Platform(
    contentCache = MemoryFile(),
    localStore = MemoryFile(),
    googleIdTokens = { GoogleIdToken.Failed("Google sign-in is not on iOS yet") },
    share = {},
    shareImage = {},
    incomingLinks = IncomingLinks(),
    language = object : LanguageSetting {
        override fun current() = AppLanguage.DEFAULT
        override fun set(language: AppLanguage) = Unit
    },
    versionName = "1.0.0",
    // Firestore's minimum counts Android builds, so until iOS has its own (Task 6) this build is never too old.
    versionCode = Int.MAX_VALUE,
    update = {},
    reduceMotion = false,
)

/** Forgets everything when the app closes. */
private class MemoryFile : ContentCache, LocalStore {
    private var text: String? = null

    override suspend fun read(): String? = text

    override suspend fun write(text: String) {
        this.text = text
    }
}
