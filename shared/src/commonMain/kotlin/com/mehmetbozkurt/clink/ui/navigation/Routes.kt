package com.mehmetbozkurt.clink.ui.navigation

import com.mehmetbozkurt.clink.game.GameId
import kotlinx.serialization.Serializable

@Serializable
data object WelcomeRoute

/** Google sign-in for the host (Plan 3). */
@Serializable
data object SignInRoute

/** First profile setup ([editing] false) or editing it from the account screen. */
@Serializable
data class ProfileSetupRoute(val editing: Boolean)

/** Settings (spec 2026-11-24-home-and-settings §5), from the home screen's gear. */
@Serializable
data object SettingsRoute

/** The cards hidden on this phone (spec 2026-12-23-hide-card), from settings. */
@Serializable
data object HiddenCardsRoute

/** The user's own decks (spec 2026-12-23-custom-decks), from settings and the level screen. */
@Serializable
data object MyDecksRoute

/** Writing a new deck, or changing the one with [deckId]. */
@Serializable
data class DeckEditorRoute(val deckId: String? = null)

/** Admins only: approving decks for online play. */
@Serializable
data object DeckReviewRoute

/** A guest's name and avatar, edited from settings and kept on this phone. */
@Serializable
data object GuestProfileRoute

/** The Join tour on its own, replayed from settings. */
@Serializable
data object JoinTourRoute

@Serializable
data object GameListRoute

@Serializable
data class ModeRoute(val game: GameId)

@Serializable
data class PlayersRoute(val game: GameId)

/** Online (Plan 4): the host picks the level, then the lobby is created. */
@Serializable
data class OnlineLevelRoute(val game: GameId)

/** The lobby this phone is in ([com.mehmetbozkurt.clink.online.LobbyLauncher.active]) and its games. */
@Serializable
data object OnlineRoomRoute

/** Joining with a code; [code] is filled in when an invite link opened the app. */
@Serializable
data class JoinRoute(val code: String? = null)

@Serializable
data class LevelRoute(val game: GameId, val players: List<String>)

// Every game route carries its [decks] as DeckChoice keys (spec 2026-12-23-deck-mix): one deck, or a Clink+ mix.

@Serializable
data class TruthOrDareRoute(val players: List<String>, val decks: List<String>)

@Serializable
data class SpinTheBottleRoute(val players: List<String>, val decks: List<String>)

@Serializable
data class MostLikelyRoute(val players: List<String>, val decks: List<String>)

/** "Ben Hiç…" keeps no players, only the decks. */
@Serializable
data class NeverHaveIEverRoute(val decks: List<String>)

/** Picking the two match players when there are more than two (indexes into [players]). */
@Serializable
data class CupPongSetupRoute(
    val players: List<String>,
    val decks: List<String>,
    val previousWinner: Int? = null,
    val previousLoser: Int? = null,
)

/** One Cup Pong match: [first] and [second] index into the full session list [players]; [first] throws first. */
@Serializable
data class CupPongRoute(val players: List<String>, val decks: List<String>, val first: Int, val second: Int)

/** [matchWinner] and [matchLoser] (indexes into [players]) let Cup Pong's "Play again" keep the winner on. */
@Serializable
data class GameOverRoute(
    val game: GameId,
    val players: List<String>,
    val decks: List<String>,
    val matchWinner: Int? = null,
    val matchLoser: Int? = null,
)

/** Tonight's titles (spec 2026-12-23-night-summary), from the game over screen or the host's lobby. */
@Serializable
data object NightSummaryRoute

/** The store; [themeId] is the locked theme it was opened from, if any (its deck shows first). */
@Serializable
data class StoreRoute(val themeId: String? = null)

/** Pick the Clink+ theme packs, right after buying Clink+. */
@Serializable
data object PickPacksRoute

/** The Play onboarding tour (spec §5.4); [replay] when opened from "How to play?" rather than the first Play tap. */
@Serializable
data class PlayTourRoute(val replay: Boolean)
