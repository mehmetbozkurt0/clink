package com.mehmetbozkurt.clink

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalHapticFeedback
import com.mehmetbozkurt.clink.night.NightCounts
import com.mehmetbozkurt.clink.night.NightLog
import com.mehmetbozkurt.clink.ui.components.SwitchableHaptics
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import com.mehmetbozkurt.clink.account.FirebaseAuthService
import com.mehmetbozkurt.clink.account.FirestoreProfileRepository
import com.mehmetbozkurt.clink.content.ContentRepository
import com.mehmetbozkurt.clink.content.FirestoreContentRemote
import com.mehmetbozkurt.clink.content.CustomDeck
import com.mehmetbozkurt.clink.content.FirestoreCustomDeckRepository
import com.mehmetbozkurt.clink.content.FirestoreDeckReview
import com.mehmetbozkurt.clink.content.loadBundledCatalog
import com.mehmetbozkurt.clink.content.loadBundledPacks
import com.mehmetbozkurt.clink.online.LobbyLauncher
import com.mehmetbozkurt.clink.online.RtdbLobbyRepository
import com.mehmetbozkurt.clink.online.FirestorePlayerReports
import com.mehmetbozkurt.clink.prefs.PrefsRepository
import com.mehmetbozkurt.clink.ui.components.WallBackground
import com.mehmetbozkurt.clink.ui.navigation.ClinkNavHost
import com.mehmetbozkurt.clink.ui.screens.ForceUpdateScreen
import com.mehmetbozkurt.clink.update.fetchMinVersionCode
import com.mehmetbozkurt.clink.update.mustUpdate
import com.mehmetbozkurt.clink.ui.theme.ClinkColors
import com.mehmetbozkurt.clink.ui.theme.ClinkFonts
import com.mehmetbozkurt.clink.ui.theme.ClinkTheme
import com.mehmetbozkurt.clink.content.ContentLibrary
import com.mehmetbozkurt.clink.content.ContentStore
import com.mehmetbozkurt.clink.content.ContentParser
import com.mehmetbozkurt.clink.content.ParsedContent
import com.mehmetbozkurt.clink.purchase.Billing
import com.mehmetbozkurt.clink.purchase.CustomerInfo
import com.mehmetbozkurt.clink.purchase.EntitlementIds
import com.mehmetbozkurt.clink.purchase.Entitlements
import com.mehmetbozkurt.clink.purchase.EntitlementsSource
import com.mehmetbozkurt.clink.purchase.FakeBilling
import com.mehmetbozkurt.clink.purchase.FirestorePicksRepository
import com.mehmetbozkurt.clink.purchase.RevenueCatBilling
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlin.random.Random

@Composable
fun App(platform: Platform) {
    ClinkTheme {
        WallBackground {
            val container by produceState<AppContainer?>(initialValue = null) {
                val content = ContentRepository(platform.contentCache, FirestoreContentRemote(), ::loadBundledPacks, ::loadBundledCatalog)
                val auth = FirebaseAuthService(scope = this)
                // The unlocked build: the app's own free cards plus every paid card, with everything bought.
                val unlocked = platform.unlockedContent?.let(ContentParser::parseContent)
                // The store through RevenueCat; the in-memory store only in the unlocked build, or when the build has
                // no RevenueCat key.
                val revenueCatKey = platform.revenueCatApiKey
                val billing: Billing = when {
                    unlocked != null -> FakeBilling(everythingBought(unlocked))
                    revenueCatKey != null -> RevenueCatBilling(revenueCatKey)
                    else -> FakeBilling()
                }
                val picks = FirestorePicksRepository(auth.user, this)
                val rights = EntitlementsSource(billing, picks, this)
                // Loaded before the container is published, so screens never see default prefs by mistake.
                val prefs = PrefsRepository(platform.localStore).also { it.load() }
                val customDecks = FirestoreCustomDeckRepository(auth.user, this)
                val store = ContentStore.create(
                    content, rights.entitlements, this,
                    initial = unlocked?.let { ParsedContent(loadBundledPacks() + it.packs, it.themes) },
                    prefs = prefs.prefs,
                    customDecks = customDecks.decks,
                )
                // Purchases belong to the Firebase uid; guests can't buy.
                launch {
                    auth.user.map { it?.takeUnless { u -> u.isAnonymous }?.uid }.distinctUntilChanged().collect { uid ->
                        runCatching { if (uid != null) billing.logIn(uid) else billing.logOut() }
                    }
                }
                val night = NightLog(prefs, this)
                val deckReview = FirestoreDeckReview(auth.user, this)
                value = AppContainer(
                    content = store,
                    auth = auth,
                    profiles = FirestoreProfileRepository(),
                    googleIdTokens = platform.googleIdTokens,
                    lobbies = OnlineProcess.launcher({ store.library.value }, { rights.entitlements.value }, night::record, customDecks::approved),
                    share = platform.share,
                    shareImage = platform.shareImage,
                    incomingLinks = platform.incomingLinks,
                    prefs = prefs,
                    night = night,
                    language = platform.language,
                    versionName = platform.versionName,
                    reduceMotion = platform.reduceMotion,
                    billing = billing,
                    picks = picks,
                    customDecks = customDecks,
                    deckReview = deckReview,
                    playerReports = FirestorePlayerReports(auth.user, deckReview.isAdmin, this),
                    entitlements = rights.entitlements,
                    apple = platform.apple,
                    storeFront = platform.storeFront,
                )
                // Newer content is downloaded in the background and used from the next start on (not in the unlocked
                // build, which never reads it).
                if (unlocked == null) content.refresh()
            }
            val loaded = container
            if (loaded == null) {
                // While the content loads, show the logo instead of an empty wall.
                Text(
                    text = buildAnnotatedString {
                        append("clink")
                        withStyle(SpanStyle(color = ClinkColors.Pink)) { append(".") }
                    },
                    modifier = Modifier.align(Alignment.Center),
                    color = ClinkColors.Acid,
                    style = TextStyle(fontFamily = ClinkFonts.spray, fontSize = 56.sp),
                )
            } else {
                // The settings switch sits in front of the phone's haptics for every screen.
                val platformHaptics = LocalHapticFeedback.current
                val haptics = remember(platformHaptics, loaded) { SwitchableHaptics(platformHaptics) { loaded.prefs.prefs.value.hapticsOn } }
                // Checked once per start; an old build stays locked until it is updated (spec 2026-12-10-forced-update).
                val minVersionCode by produceState<Int?>(initialValue = null) { value = fetchMinVersionCode(platform.storeFront.minVersionField) }
                if (mustUpdate(platform.versionCode, minVersionCode)) {
                    ForceUpdateScreen(platform.storeFront, onUpdate = platform.update)
                } else {
                    CompositionLocalProvider(LocalAppContainer provides loaded, LocalHapticFeedback provides haptics) { ClinkNavHost() }
                }
            }
        }
    }
}

/** Lifetime Clink+ and every theme of [content], as the unlocked build's fake store starts. */
private fun everythingBought(content: ParsedContent) = CustomerInfo(
    active = setOf(EntitlementIds.PLUS) + content.themes.map { EntitlementIds.pack(it.id) },
    expired = emptySet(),
    lifetime = true,
)

/**
 * One lobby launcher for the whole process. The Activity (and this composition) is rebuilt on a theme, language or
 * font change; a running lobby must survive that, and leaving it must finish even after its screen is gone.
 */
private object OnlineProcess {
    private var launcher: LobbyLauncher? = null

    /** The newest composition's cards: the launcher outlives the composition that created it. */
    private var library: () -> ContentLibrary = { ContentLibrary(emptyList()) }

    /** The newest composition's rights, for the same reason. */
    private var entitlements: () -> Entitlements = { Entitlements.NONE }

    /** The newest composition's night summary, for the same reason. */
    private var onNight: (NightCounts) -> Unit = {}

    /** The newest composition's deck source, for the same reason. */
    private var loadDeck: suspend (String) -> CustomDeck? = { null }

    fun launcher(
        library: () -> ContentLibrary,
        entitlements: () -> Entitlements,
        onNight: (NightCounts) -> Unit,
        loadDeck: suspend (String) -> CustomDeck?,
    ): LobbyLauncher {
        this.library = library
        this.entitlements = entitlements
        this.onNight = onNight
        this.loadDeck = loadDeck
        return launcher ?: LobbyLauncher(
            RtdbLobbyRepository(), { this.library() }, Random.Default, CoroutineScope(SupervisorJob() + Dispatchers.Main),
            entitlements = { this.entitlements() },
            onNight = { this.onNight(it) },
            loadDeck = { this.loadDeck(it) },
        ).also { launcher = it }
    }
}
