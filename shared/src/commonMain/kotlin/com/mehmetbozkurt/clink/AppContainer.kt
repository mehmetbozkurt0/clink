package com.mehmetbozkurt.clink

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
import com.mehmetbozkurt.clink.account.AppleSignIn
import com.mehmetbozkurt.clink.account.AuthService
import com.mehmetbozkurt.clink.account.GoogleIdTokenProvider
import com.mehmetbozkurt.clink.account.ProfileRepository
import com.mehmetbozkurt.clink.content.ContentLibrary
import com.mehmetbozkurt.clink.content.ContentStore
import com.mehmetbozkurt.clink.content.CustomDeckRepository
import com.mehmetbozkurt.clink.content.DeckReview
import com.mehmetbozkurt.clink.night.NightLog
import com.mehmetbozkurt.clink.online.LobbyLauncher
import com.mehmetbozkurt.clink.online.PlayerReports
import com.mehmetbozkurt.clink.prefs.LanguageSetting
import com.mehmetbozkurt.clink.prefs.PrefsRepository
import com.mehmetbozkurt.clink.purchase.Billing
import com.mehmetbozkurt.clink.purchase.Entitlements
import com.mehmetbozkurt.clink.purchase.PicksRepository
import com.mehmetbozkurt.clink.purchase.StoreFront
import kotlinx.coroutines.flow.StateFlow
import kotlin.random.Random

/**
 * App-wide singletons. Game ViewModels take [library] and [random] from here; account screens take the account parts
 * ([apple] only on iOS); [storeFront] is the store the app came from;
 * online play takes [lobbies], [share] (the share sheet) and [incomingLinks] (invite links that opened the app); settings
 * take [language] and [versionName]; the home screen keeps still when [reduceMotion]. Clink+ screens take [billing],
 * [picks] and [entitlements] (what the user may play). [night] counts the games for the night summary, which goes out
 * through [shareImage]. [customDecks] are the decks the user wrote, [deckReview] their approval for
 * online play. [playerReports] takes reports about other players.
 */
class AppContainer(
    val content: ContentStore,
    val auth: AuthService,
    val profiles: ProfileRepository,
    val googleIdTokens: GoogleIdTokenProvider,
    val lobbies: LobbyLauncher,
    val share: (String) -> Unit,
    val shareImage: suspend (ImageBitmap) -> Unit,
    val incomingLinks: IncomingLinks,
    val prefs: PrefsRepository,
    val night: NightLog,
    val language: LanguageSetting,
    val versionName: String,
    val reduceMotion: Boolean,
    val billing: Billing,
    val picks: PicksRepository,
    val customDecks: CustomDeckRepository,
    val deckReview: DeckReview,
    val playerReports: PlayerReports,
    val entitlements: StateFlow<Entitlements>,
    val apple: AppleSignIn? = null,
    val storeFront: StoreFront = StoreFront.GOOGLE_PLAY,
    val random: Random = Random.Default,
) {
    /** The cards playable right now; read it when a game starts, it changes after a purchase. */
    val library: ContentLibrary get() = content.library.value
}

val LocalAppContainer = staticCompositionLocalOf<AppContainer> { error("AppContainer not provided") }
