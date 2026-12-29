package com.mehmetbozkurt.clink

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.window.ComposeUIViewController
import com.mehmetbozkurt.clink.account.AppleSignIn
import com.mehmetbozkurt.clink.account.GoogleIdTokenProvider
import com.mehmetbozkurt.clink.prefs.AppLanguage
import platform.Foundation.NSBundle
import platform.UIKit.UIAccessibilityIsReduceMotionEnabled
import platform.UIKit.UIViewController

/**
 * The whole app as one view controller, shown by iosApp, which brings the two sign-in sheets and the links that open the
 * app. Firebase must be configured before this is called.
 */
fun MainViewController(googleIdTokens: GoogleIdTokenProvider, apple: AppleSignIn, incomingLinks: IncomingLinks): UIViewController {
    val language = IosLanguageSetting()
    lateinit var screen: UIViewController
    val platform = Platform(
        contentCache = AppFile("content-cache.json", backedUp = true),
        localStore = AppFile("local-prefs.json", backedUp = false),
        googleIdTokens = googleIdTokens,
        apple = apple,
        share = { text -> shareText(screen, text) },
        shareImage = { image -> shareImage(screen, image) },
        incomingLinks = incomingLinks,
        language = language,
        versionName = NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String ?: "",
        // Firestore's minimum counts Android builds, so until iOS has its own (Task 6) this build is never too old.
        versionCode = Int.MAX_VALUE,
        update = {},
        reduceMotion = UIAccessibilityIsReduceMotionEnabled(),
    )
    screen = ComposeUIViewController {
        CompositionLocalProvider(LocalShownLanguage provides language.shown) { App(platform) }
    }
    return screen
}

/**
 * Nobody reads it: a static local that changes redraws everything below it, and each text then finds the new language.
 * The open screen and the way back stay as they are.
 */
private val LocalShownLanguage = staticCompositionLocalOf { AppLanguage.DEFAULT }
