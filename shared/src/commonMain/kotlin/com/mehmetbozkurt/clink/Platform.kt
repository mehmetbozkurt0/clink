package com.mehmetbozkurt.clink

import androidx.compose.ui.graphics.ImageBitmap
import com.mehmetbozkurt.clink.account.AppleSignIn
import com.mehmetbozkurt.clink.account.GoogleIdTokenProvider
import com.mehmetbozkurt.clink.content.ContentCache
import com.mehmetbozkurt.clink.prefs.LanguageSetting
import com.mehmetbozkurt.clink.prefs.LocalStore
import com.mehmetbozkurt.clink.purchase.StoreFront
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * What only the platform can provide, passed in by MainActivity: file storage, the Google account picker, the share
 * sheet, invite links that opened the app, the app language, the version name and code, Play's update page, and whether the phone's animations
 * are turned off ([reduceMotion]).
 */
class Platform(
    val contentCache: ContentCache,
    val localStore: LocalStore,
    val googleIdTokens: GoogleIdTokenProvider,
    val share: (String) -> Unit,
    /** Opens the share sheet with a picture (the night summary). */
    val shareImage: suspend (ImageBitmap) -> Unit,
    val incomingLinks: IncomingLinks,
    val language: LanguageSetting,
    val versionName: String,
    /** The installed build's number (Android's versionCode), checked against Firestore's minimum (spec 2026-12-10-forced-update). */
    val versionCode: Int,
    /** Opens Play's update page for this app, or its Play Store page where Play can't show one; on iOS its App Store page. */
    val update: () -> Unit,
    val reduceMotion: Boolean,
    /**
     * The paid content file (content/paid.json) in the "unlocked" build for Mehmet's own phone, null in every other
     * build. When present, everything is open and the cards come from the app itself.
     */
    val unlockedContent: String? = null,
    /** RevenueCat's public SDK key; null when the build has none, and then nothing can really be bought. */
    val revenueCatApiKey: String? = null,
    /** Sign in with Apple, on iOS; null on Android, which offers Google only. */
    val apple: AppleSignIn? = null,
    /** The store this build comes from. */
    val storeFront: StoreFront = StoreFront.GOOGLE_PLAY,
)

/** The latest invite link the app was opened with, until the app has acted on it. */
class IncomingLinks {
    private val _link = MutableStateFlow<String?>(null)
    val link: StateFlow<String?> = _link.asStateFlow()

    fun receive(url: String?) {
        if (url != null) _link.value = url
    }

    fun consume() {
        _link.value = null
    }
}
