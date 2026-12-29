package com.mehmetbozkurt.clink

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.window.ComposeUIViewController
import com.mehmetbozkurt.clink.account.AppleSignIn
import com.mehmetbozkurt.clink.account.GoogleIdTokenProvider
import com.mehmetbozkurt.clink.prefs.AppLanguage
import com.mehmetbozkurt.clink.purchase.StoreFront
import platform.Foundation.NSBundle
import platform.Foundation.NSURL
import platform.UIKit.UIAccessibilityIsReduceMotionEnabled
import platform.UIKit.UIApplication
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
        versionName = infoValue("CFBundleShortVersionString").orEmpty(),
        versionCode = infoValue("CFBundleVersion")?.toIntOrNull() ?: Int.MAX_VALUE,
        update = { UIApplication.sharedApplication.openURL(NSURL(string = APP_PAGE_URL), emptyMap<Any?, Any>(), null) },
        reduceMotion = UIAccessibilityIsReduceMotionEnabled(),
        // Put there by iosApp's build from local.properties (git-ignored); without it nothing can really be bought.
        revenueCatApiKey = infoValue("RevenueCatApiKey"),
        storeFront = StoreFront.APP_STORE,
    )
    screen = ComposeUIViewController {
        CompositionLocalProvider(LocalShownLanguage provides language.shown) { App(platform) }
    }
    return screen
}

/** Where the app is updated. The website until the App Store gives the app its page (docs/app-store.md). */
private const val APP_PAGE_URL = "https://clink-game.com"

/** A text from the app's Info.plist. */
private fun infoValue(key: String): String? = NSBundle.mainBundle.objectForInfoDictionaryKey(key) as? String

/**
 * Nobody reads it: a static local that changes redraws everything below it, and each text then finds the new language.
 * The open screen and the way back stay as they are.
 */
private val LocalShownLanguage = staticCompositionLocalOf { AppLanguage.DEFAULT }
