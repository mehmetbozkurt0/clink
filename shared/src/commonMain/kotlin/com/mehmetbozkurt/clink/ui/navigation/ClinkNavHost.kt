package com.mehmetbozkurt.clink.ui.navigation

import androidx.navigation.NavDestination.Companion.hasRoute
import com.mehmetbozkurt.clink.purchase.cleanDecks
import com.mehmetbozkurt.clink.purchase.homePlus
import com.mehmetbozkurt.clink.purchase.storeDot
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavOptionsBuilder
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.mehmetbozkurt.clink.LocalAppContainer
import com.mehmetbozkurt.clink.account.AccountSession
import com.mehmetbozkurt.clink.account.Avatars
import com.mehmetbozkurt.clink.account.PlayGate
import com.mehmetbozkurt.clink.account.saveGuestProfile
import com.mehmetbozkurt.clink.account.suggestedName
import com.mehmetbozkurt.clink.content.DeckChoice
import com.mehmetbozkurt.clink.content.Level
import com.mehmetbozkurt.clink.content.decksFromKeys
import com.mehmetbozkurt.clink.content.displayLevel
import com.mehmetbozkurt.clink.content.keys
import com.mehmetbozkurt.clink.game.GameId
import com.mehmetbozkurt.clink.game.cuppong.CupPongScreen
import com.mehmetbozkurt.clink.game.cuppong.CupPongSetupScreen
import com.mehmetbozkurt.clink.game.cuppong.suggestedMatchup
import com.mehmetbozkurt.clink.game.spinthebottle.SpinTheBottleScreen
import com.mehmetbozkurt.clink.game.mostlikely.MostLikelyScreen
import com.mehmetbozkurt.clink.game.neverhaveiever.NeverHaveIEverScreen
import com.mehmetbozkurt.clink.game.truthordare.TruthOrDareScreen
import com.mehmetbozkurt.clink.online.Member
import com.mehmetbozkurt.clink.online.codeFromLink
import com.mehmetbozkurt.clink.resources.Res
import com.mehmetbozkurt.clink.resources.cancel
import com.mehmetbozkurt.clink.resources.done_button
import com.mehmetbozkurt.clink.resources.err_lobby_create
import com.mehmetbozkurt.clink.resources.start_button
import com.mehmetbozkurt.clink.resources.try_again
import com.mehmetbozkurt.clink.ui.components.LocalMixedDeck
import com.mehmetbozkurt.clink.ui.components.PosterDialog
import com.mehmetbozkurt.clink.ui.components.rememberTermsGate
import com.mehmetbozkurt.clink.ui.night.NightSummaryScreen
import com.mehmetbozkurt.clink.ui.online.JoinScreen
import com.mehmetbozkurt.clink.ui.online.OnlineRoomScreen
import com.mehmetbozkurt.clink.ui.onboarding.OnboardingPager
import com.mehmetbozkurt.clink.ui.onboarding.TourExit
import com.mehmetbozkurt.clink.ui.onboarding.joinTourCards
import com.mehmetbozkurt.clink.ui.onboarding.playTourCards
import com.mehmetbozkurt.clink.ui.online.guestDefaults
import com.mehmetbozkurt.clink.ui.screens.GameListScreen
import com.mehmetbozkurt.clink.ui.screens.GameOverScreen
import com.mehmetbozkurt.clink.ui.screens.LevelSelectScreen
import com.mehmetbozkurt.clink.ui.purchase.PickPacksScreen
import com.mehmetbozkurt.clink.ui.purchase.StoreScreen
import com.mehmetbozkurt.clink.ui.screens.ModeSelectScreen
import com.mehmetbozkurt.clink.ui.screens.PlayerSetupScreen
import com.mehmetbozkurt.clink.ui.screens.ProfileSetupScreen
import com.mehmetbozkurt.clink.ui.screens.SignInScreen
import com.mehmetbozkurt.clink.ui.screens.WelcomeScreen
import com.mehmetbozkurt.clink.ui.decks.DeckEditorScreen
import com.mehmetbozkurt.clink.ui.decks.DeckReviewScreen
import com.mehmetbozkurt.clink.ui.decks.MyDecksScreen
import com.mehmetbozkurt.clink.ui.settings.HiddenCardsScreen
import com.mehmetbozkurt.clink.ui.settings.SettingsScreen
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

private const val TransitionMillis = 250
private const val PredictiveFadeMillis = TransitionMillis * 3 / 10

@Composable
fun ClinkNavHost(navController: NavHostController = rememberNavController()) {
    val container = LocalAppContainer.current

    /** [matchWinner]/[matchLoser]: Cup Pong's previous match, so the winner stays on. */
    fun startGame(
        game: GameId,
        players: List<String>,
        decks: List<DeckChoice>,
        matchWinner: Int? = null,
        matchLoser: Int? = null,
        options: NavOptionsBuilder.() -> Unit = {},
    ) {
        // Rights may have changed since the choice (e.g. Clink+ lapsed before "Play again"): spec 2026-12-23-deck-mix.
        val keys = container.entitlements.value.cleanDecks(decks).keys()
        val route: Any = when (game) {
            GameId.TRUTH_OR_DARE -> TruthOrDareRoute(players, keys)
            GameId.SPIN_THE_BOTTLE -> SpinTheBottleRoute(players, keys)
            GameId.MOST_LIKELY_TO -> MostLikelyRoute(players, keys)
            GameId.NEVER_HAVE_I_EVER -> NeverHaveIEverRoute(keys)
            GameId.CUP_PONG -> if (players.size == 2) {
                val matchup = suggestedMatchup(2, matchWinner, matchLoser)
                CupPongRoute(players, keys, matchup.first, matchup.second)
            } else {
                CupPongSetupRoute(players, keys, matchWinner, matchLoser)
            }
        }
        navController.navigate(route, options)
    }

    // The on-screen ‹ does exactly what system back does: pop this screen.
    fun NavBackStackEntry.back() = ifResumed { navController.popBackStack() }

    // The host and their profile (spec §4: the host needs an account). Loaded when the user changes, so the
    // Welcome badge shows up; Play asks the session where to go.
    val session = remember(container) { AccountSession(container.auth, container.profiles) }
    val scope = rememberCoroutineScope()
    val user by container.auth.user.collectAsState()
    LaunchedEffect(user?.uid) { session.gate() }
    var gating by remember { mutableStateOf<Job?>(null) }

    // An invite link (spec §5.1) opens the join screen with its code, whatever screen is showing.
    val link by container.incomingLinks.link.collectAsState()
    LaunchedEffect(link) {
        val url = link ?: return@LaunchedEffect
        container.incomingLinks.consume()
        val code = codeFromLink(url) ?: return@LaunchedEffect
        // The link of the lobby this phone is already in just brings that lobby back.
        if (code == container.lobbies.active.value?.code) {
            navController.popBackStack(OnlineRoomRoute, inclusive = false)
        } else {
            navController.navigate(JoinRoute(code))
        }
    }

    /**
     * Opens what [AccountSession.gate] decides; [popUpTo] removes the screen that asked (sign-in, setup). With [game]
     * (a home poster) a ready player lands on that game's mode screen instead of the game list.
     */
    fun goByGate(game: GameId? = null, popUpTo: (NavOptionsBuilder.() -> Unit) = {}) {
        if (gating?.isActive == true) return
        gating = scope.launch {
            when (session.gate()) {
                PlayGate.SignIn -> navController.navigate(SignInRoute, popUpTo)
                PlayGate.SetUpProfile -> navController.navigate(ProfileSetupRoute(editing = false), popUpTo)
                PlayGate.Play -> navController.navigate(if (game != null) ModeRoute(game) else GameListRoute, popUpTo)
            }
        }
    }

    // Every navigation goes through entry.ifResumed, so a double tap can't open the same screen twice.
    // Short slide + fade between screens (design §3.4); going back reverses it.
    NavHost(
        navController = navController,
        startDestination = WelcomeRoute,
        enterTransition = { slideInHorizontally(tween(TransitionMillis)) { it / 8 } + fadeIn(tween(TransitionMillis)) },
        exitTransition = { slideOutHorizontally(tween(TransitionMillis)) { -it / 8 } + fadeOut(tween(TransitionMillis)) },
        popEnterTransition = { slideInHorizontally(tween(TransitionMillis)) { -it / 8 } + fadeIn(tween(TransitionMillis)) },
        popExitTransition = { slideOutHorizontally(tween(TransitionMillis)) { it / 8 } + fadeOut(tween(TransitionMillis)) },
        // The back swipe scrubs these with the finger. Screens have no background of their own, so the old one fades
        // out first and only then the new one fades in: the two never show through each other, and a long swipe
        // already shows the screen it goes back to. (The library default shrinks the old screen over the new one.)
        predictivePopEnterTransition = {
            slideInHorizontally(tween(TransitionMillis)) { -it / 8 } +
                fadeIn(tween(PredictiveFadeMillis, delayMillis = PredictiveFadeMillis))
        },
        predictivePopExitTransition = {
            slideOutHorizontally(tween(TransitionMillis)) { it / 8 } + fadeOut(tween(PredictiveFadeMillis))
        },
    ) {
        composable<WelcomeRoute> { entry ->
            WelcomeScreen(
                animated = !container.reduceMotion,
                onPlay = {
                    entry.ifResumed {
                        if (container.prefs.prefs.value.playTourSeen) goByGate() else navController.navigate(PlayTourRoute(replay = false))
                    }
                },
                // A poster goes the same way as PLAY; only a ready player skips the game list. The first run still
                // ends on the game list (spec 2026-12-01-home-poster-tap).
                onGame = { game ->
                    entry.ifResumed {
                        if (container.prefs.prefs.value.playTourSeen) goByGate(game = game) else navController.navigate(PlayTourRoute(replay = false))
                    }
                },
                onJoin = { entry.ifResumed { navController.navigate(JoinRoute()) } },
                onSettings = { entry.ifResumed { navController.navigate(SettingsRoute) } },
                plus = homePlus(container.entitlements.collectAsState().value, container.content.library.collectAsState().value.themes.map { it.id }),
                storeDot = storeDot(
                    container.entitlements.collectAsState().value,
                    container.content.library.collectAsState().value.themes.map { it.id },
                    container.prefs.prefs.collectAsState().value.storeSeenThemes,
                ),
                onStore = { entry.ifResumed { navController.navigate(StoreRoute()) } },
            )
        }
        composable<PlayTourRoute> { entry ->
            val replay = entry.toRoute<PlayTourRoute>().replay
            OnboardingPager(
                cards = playTourCards(withApple = container.apple != null),
                lastLabel = if (replay) Res.string.done_button else Res.string.start_button,
                onExit = { exit ->
                    // Skip, finish and back-out all mark the tour seen. After an Activity recreation onExit can fire
                    // again, so only the entry that is still on top may navigate.
                    scope.launch { container.prefs.update { it.copy(playTourSeen = true) } }
                    if (navController.currentBackStackEntry == entry) {
                        if (replay || exit == TourExit.BACKED_OUT) {
                            navController.popBackStack()
                        } else {
                            goByGate { popUpTo<PlayTourRoute> { inclusive = true } }
                        }
                    }
                },
            )
        }
        composable<SignInRoute> { entry ->
            SignInScreen(
                onSignedIn = {
                    // Opened by the store's sign-in gate or from settings: go back there instead of on to a game.
                    val from = navController.previousBackStackEntry?.destination
                    if (from?.hasRoute<StoreRoute>() == true || from?.hasRoute<SettingsRoute>() == true) {
                        entry.back()
                    } else {
                        goByGate { popUpTo<SignInRoute> { inclusive = true } }
                    }
                },
                onBack = { entry.back() },
            )
        }
        composable<ProfileSetupRoute> { entry ->
            val editing = entry.toRoute<ProfileSetupRoute>().editing
            val current = session.profile
            ProfileSetupScreen(
                onSave = { session.save(it) },
                initialName = if (editing && current != null) current.displayName else suggestedName(user?.googleName),
                initialAvatar = current?.avatarId ?: Avatars.ids.first(),
                onSaved = {
                    entry.ifResumed {
                        if (editing) {
                            navController.popBackStack()
                        } else {
                            navController.navigate(GameListRoute) { popUpTo<ProfileSetupRoute> { inclusive = true } }
                        }
                    }
                },
                onBack = { entry.back() },
            )
        }
        composable<SettingsRoute> { entry ->
            SettingsScreen(
                session = session,
                onEditProfile = {
                    entry.ifResumed {
                        val signedIn = user?.let { !it.isAnonymous } == true
                        if (!signedIn) {
                            navController.navigate(GuestProfileRoute)
                        } else if (gating?.isActive != true) {
                            // Read the profile first (as Play does), so an unread profile is never overwritten.
                            gating = scope.launch {
                                when (session.gate()) {
                                    PlayGate.SignIn -> navController.navigate(SignInRoute)
                                    else -> navController.navigate(ProfileSetupRoute(editing = true))
                                }
                            }
                        }
                    }
                },
                onPlayTour = { entry.ifResumed { navController.navigate(PlayTourRoute(replay = true)) } },
                onJoinTour = { entry.ifResumed { navController.navigate(JoinTourRoute) } },
                onSignedOut = { navController.popBackStack(WelcomeRoute, inclusive = false) },
                onDeleted = { navController.popBackStack(WelcomeRoute, inclusive = false) },
                onBack = { entry.back() },
                onSignIn = { entry.ifResumed { navController.navigate(SignInRoute) } },
                onClinkPlus = { entry.ifResumed { navController.navigate(StoreRoute()) } },
                onHiddenCards = { entry.ifResumed { navController.navigate(HiddenCardsRoute) } },
                onMyDecks = { entry.ifResumed { navController.navigate(MyDecksRoute) } },
                onDeckReview = { entry.ifResumed { navController.navigate(DeckReviewRoute) } },
            )
        }
        composable<DeckReviewRoute> { entry -> DeckReviewScreen(onBack = { entry.back() }) }
        composable<HiddenCardsRoute> { entry -> HiddenCardsScreen(onBack = { entry.back() }) }
        composable<MyDecksRoute> { entry ->
            MyDecksScreen(
                onOpen = { id -> entry.ifResumed { navController.navigate(DeckEditorRoute(id)) } },
                onSeePlus = { entry.ifResumed { navController.navigate(StoreRoute()) } },
                onBack = { entry.back() },
            )
        }
        composable<DeckEditorRoute> { entry ->
            DeckEditorScreen(
                deckId = entry.toRoute<DeckEditorRoute>().deckId,
                onSeePlus = { entry.ifResumed { navController.navigate(StoreRoute()) } },
                onDone = { entry.back() },
            )
        }
        composable<GuestProfileRoute> { entry ->
            val defaults = remember { guestDefaults(null, container.prefs.prefs.value, container.random) }
            ProfileSetupScreen(
                onSave = { saveGuestProfile(container.prefs, it) },
                initialName = defaults.name,
                initialAvatar = defaults.avatarId,
                onSaved = { entry.ifResumed { navController.popBackStack() } },
                onBack = { entry.back() },
            )
        }
        composable<JoinTourRoute> { entry ->
            OnboardingPager(
                cards = joinTourCards(),
                lastLabel = Res.string.done_button,
                onExit = {
                    // As the Play tour: marks it seen; only the entry still on top may pop (onExit can fire again
                    // after an Activity recreation).
                    scope.launch { container.prefs.update { it.copy(joinTourSeen = true) } }
                    if (navController.currentBackStackEntry == entry) navController.popBackStack()
                },
            )
        }
        composable<GameListRoute> { entry ->
            GameListScreen(onGame = { game -> entry.ifResumed { navController.navigate(ModeRoute(game)) } }, onBack = { entry.back() })
        }
        composable<ModeRoute>(typeMap = gameRouteTypes) { entry ->
            val route = entry.toRoute<ModeRoute>()
            ModeSelectScreen(
                game = route.game,
                onLocal = {
                    entry.ifResumed {
                        // A game that never shows a player skips the names (spec 2026-12-01-never-have-i-ever).
                        navController.navigate(if (route.game.needsNames) PlayersRoute(route.game) else LevelRoute(route.game, emptyList()))
                    }
                },
                onOnline = { entry.ifResumed { navController.navigate(OnlineLevelRoute(route.game)) } },
                onBack = { entry.back() },
            )
        }
        composable<OnlineLevelRoute>(typeMap = gameRouteTypes) { entry ->
            val route = entry.toRoute<OnlineLevelRoute>()
            var creating by remember { mutableStateOf(false) }
            val withTerms = rememberTermsGate()
            // The decks whose lobby couldn't be created.
            var failedChoice by remember { mutableStateOf<List<DeckChoice>?>(null) }
            // The host is signed in with a profile here: the game list is behind the account gate.
            fun create(decks: List<DeckChoice>) {
                val uid = user?.uid
                val profile = session.profile
                if (creating || uid == null || profile == null) return
                creating = true
                scope.launch {
                    val host = Member(uid, profile.displayName, profile.avatarId, joinedAt = 0)
                    val lobby = container.lobbies.create(host, route.game, decks)
                    creating = false
                    if (lobby == null) {
                        failedChoice = decks
                    } else {
                        entry.ifResumed { navController.navigate(OnlineRoomRoute) { popUpTo<OnlineLevelRoute> { inclusive = true } } }
                    }
                }
            }
            LevelSelectScreen(
                game = route.game,
                onChoice = { decks -> entry.ifResumed { withTerms { create(decks) } } },
                onPaywall = { theme -> entry.ifResumed { navController.navigate(StoreRoute(theme)) } },
                onBack = { entry.back() },
            )
            failedChoice?.let { decks ->
                PosterDialog(
                    title = stringResource(Res.string.err_lobby_create),
                    confirmText = stringResource(Res.string.try_again),
                    cancelText = stringResource(Res.string.cancel),
                    onConfirm = { failedChoice = null; create(decks) },
                    onDismiss = { failedChoice = null },
                )
            }
        }
        composable<OnlineRoomRoute> { entry ->
            // Not entry.ifResumed: the room can end while its enter transition still runs.
            OnlineRoomScreen(
                onExit = { if (navController.currentBackStackEntry == entry) navController.popBackStack() },
                onSeePlus = { entry.ifResumed { navController.navigate(StoreRoute()) } },
                onNight = { entry.ifResumed { navController.navigate(NightSummaryRoute) } },
            )
        }
        composable<JoinRoute> { entry ->
            val route = entry.toRoute<JoinRoute>()
            JoinScreen(
                initialCode = route.code,
                profile = session.profile.takeIf { user?.isAnonymous == false },
                onJoined = { entry.ifResumed { navController.navigate(OnlineRoomRoute) { popUpTo<JoinRoute> { inclusive = true } } } },
                onBack = { entry.back() },
            )
        }
        composable<PlayersRoute>(typeMap = gameRouteTypes) { entry ->
            val route = entry.toRoute<PlayersRoute>()
            PlayerSetupScreen(
                onContinue = { players -> entry.ifResumed { navController.navigate(LevelRoute(route.game, players)) } },
                onBack = { entry.back() },
                minPlayers = route.game.minPlayers,
            )
        }
        composable<LevelRoute>(typeMap = gameRouteTypes) { entry ->
            val route = entry.toRoute<LevelRoute>()
            LevelSelectScreen(
                game = route.game,
                onChoice = { decks -> entry.ifResumed { startGame(route.game, route.players, decks) } },
                onPaywall = { theme -> entry.ifResumed { navController.navigate(StoreRoute(theme)) } },
                onMyDecks = { entry.ifResumed { navController.navigate(MyDecksRoute) } },
                onBack = { entry.back() },
            )
        }
        composable<MostLikelyRoute> { entry ->
            val route = entry.toRoute<MostLikelyRoute>()
            CompositionLocalProvider(LocalMixedDeck provides (route.decks.size > 1)) {
                MostLikelyScreen(
                    players = route.players,
                    decks = decksFromKeys(route.decks),
                    onSeePlus = { entry.ifResumed { navController.navigate(StoreRoute()) } },
                    onEnd = {
                        entry.ifResumed {
                            navController.navigate(GameOverRoute(GameId.MOST_LIKELY_TO, route.players, route.decks)) {
                                popUpTo<MostLikelyRoute> { inclusive = true }
                            }
                        }
                    },
                )
            }
        }
        composable<TruthOrDareRoute> { entry ->
            val route = entry.toRoute<TruthOrDareRoute>()
            CompositionLocalProvider(LocalMixedDeck provides (route.decks.size > 1)) {
                TruthOrDareScreen(
                    players = route.players,
                    decks = decksFromKeys(route.decks),
                    onSeePlus = { entry.ifResumed { navController.navigate(StoreRoute()) } },
                    onEnd = {
                        entry.ifResumed {
                            navController.navigate(GameOverRoute(GameId.TRUTH_OR_DARE, route.players, route.decks)) {
                                popUpTo<TruthOrDareRoute> { inclusive = true }
                            }
                        }
                    },
                )
            }
        }
        composable<SpinTheBottleRoute> { entry ->
            val route = entry.toRoute<SpinTheBottleRoute>()
            CompositionLocalProvider(LocalMixedDeck provides (route.decks.size > 1)) {
                SpinTheBottleScreen(
                    players = route.players,
                    decks = decksFromKeys(route.decks),
                    onSeePlus = { entry.ifResumed { navController.navigate(StoreRoute()) } },
                    onEnd = {
                        entry.ifResumed {
                            navController.navigate(GameOverRoute(GameId.SPIN_THE_BOTTLE, route.players, route.decks)) {
                                popUpTo<SpinTheBottleRoute> { inclusive = true }
                            }
                        }
                    },
                )
            }
        }
        composable<CupPongSetupRoute> { entry ->
            val route = entry.toRoute<CupPongSetupRoute>()
            CupPongSetupScreen(
                players = route.players,
                suggested = suggestedMatchup(route.players.size, route.previousWinner, route.previousLoser),
                previousWinner = route.previousWinner,
                onStart = { matchup ->
                    entry.ifResumed {
                        navController.navigate(CupPongRoute(route.players, route.decks, matchup.first, matchup.second)) {
                            popUpTo<CupPongSetupRoute> { inclusive = true }
                        }
                    }
                },
                onBack = { entry.back() },
            )
        }
        composable<CupPongRoute> { entry ->
            val route = entry.toRoute<CupPongRoute>()
            val matchIndexes = listOf(route.first, route.second)
            CompositionLocalProvider(LocalMixedDeck provides (route.decks.size > 1)) {
                CupPongScreen(
                    players = matchIndexes.map { route.players[it] },
                    playerIndexes = matchIndexes,
                    decks = decksFromKeys(route.decks),
                    onSeePlus = { entry.ifResumed { navController.navigate(StoreRoute()) } },
                    onMatchOver = { winner, loser ->
                        entry.ifResumed {
                            navController.navigate(
                                GameOverRoute(GameId.CUP_PONG, route.players, route.decks, matchIndexes[winner], matchIndexes[loser]),
                            ) { popUpTo<CupPongRoute> { inclusive = true } }
                        }
                    },
                    onEnd = {
                        entry.ifResumed {
                            navController.navigate(GameOverRoute(GameId.CUP_PONG, route.players, route.decks)) {
                                popUpTo<CupPongRoute> { inclusive = true }
                            }
                        }
                    },
                )
            }
        }
        composable<NeverHaveIEverRoute> { entry ->
            val route = entry.toRoute<NeverHaveIEverRoute>()
            CompositionLocalProvider(LocalMixedDeck provides (route.decks.size > 1)) {
                NeverHaveIEverScreen(
                    decks = decksFromKeys(route.decks),
                    onSeePlus = { entry.ifResumed { navController.navigate(StoreRoute()) } },
                    onEnd = {
                        entry.ifResumed {
                            navController.navigate(GameOverRoute(GameId.NEVER_HAVE_I_EVER, emptyList(), route.decks)) {
                                popUpTo<NeverHaveIEverRoute> { inclusive = true }
                            }
                        }
                    },
                )
            }
        }
        composable<StoreRoute> { entry ->
            val route = entry.toRoute<StoreRoute>()
            StoreScreen(
                themeId = route.themeId,
                onSignIn = { entry.ifResumed { navController.navigate(SignInRoute) } },
                // Not ifResumed: the store's purchase sheet may still be closing, so the screen isn't resumed yet. The
                // store is replaced, so leaving the pick screen goes back to where the store was opened from.
                onPickPacks = {
                    if (navController.currentBackStackEntry == entry) {
                        navController.navigate(PickPacksRoute) { popUpTo<StoreRoute> { inclusive = true } }
                    }
                },
                onPlay = { entry.ifResumed { navController.navigate(GameListRoute) } },
                onBack = { entry.back() },
            )
        }
        composable<PickPacksRoute> { entry ->
            PickPacksScreen(onDone = { if (navController.currentBackStackEntry == entry) navController.popBackStack() })
        }
        composable<NightSummaryRoute> { entry ->
            NightSummaryScreen(
                onSeePlus = { entry.ifResumed { navController.navigate(StoreRoute()) } },
                onBack = { entry.back() },
            )
        }
        composable<GameOverRoute>(typeMap = gameRouteTypes) { entry ->
            val route = entry.toRoute<GameOverRoute>()
            GameOverScreen(
                game = route.game,
                level = decksFromKeys(route.decks).displayLevel(),
                onNight = { entry.ifResumed { navController.navigate(NightSummaryRoute) } },
                onPlayAgain = {
                    entry.ifResumed {
                        startGame(route.game, route.players, decksFromKeys(route.decks), route.matchWinner, route.matchLoser) {
                            popUpTo<GameOverRoute> { inclusive = true }
                        }
                    }
                },
                onBackToGames = {
                    entry.ifResumed {
                        // A home poster opens its game without the game list underneath; then put the list on home.
                        if (!navController.popBackStack(GameListRoute, inclusive = false)) {
                            navController.navigate(GameListRoute) { popUpTo<WelcomeRoute> { inclusive = false } }
                        }
                    }
                },
            )
        }
    }
}
