package com.mehmetbozkurt.clink.online

import com.mehmetbozkurt.clink.content.ContentLibrary
import com.mehmetbozkurt.clink.content.Level
import com.mehmetbozkurt.clink.game.GameId
import com.mehmetbozkurt.clink.game.cuppong.CupPongState
import com.mehmetbozkurt.clink.game.mostlikely.MostLikelyState
import com.mehmetbozkurt.clink.game.spinthebottle.SpinState
import com.mehmetbozkurt.clink.game.truthordare.TruthOrDareState
import kotlinx.serialization.Serializable

/**
 * What the host publishes at `lobbies/{id}/state` (spec §10.4): the running game's state (card ids), which member uid
 * sits in which player seat, and Spin the Bottle's typed texts. [seq] goes up on every change.
 * For Cup Pong [playerUids] are the two match players; everyone else watches.
 * [cardTexts] is the one exception to "ids only": the text of the cards on screen, since guests may not own them (spec
 * 2026-12-01-clink-plus: the host's rights cover the room) or may have another version of the content.
 */
@Serializable
data class SessionState(
    val seq: Int,
    val game: GameId,
    val level: Level,
    val playerUids: List<String>,
    /** Who is refereeing, so the pure rules can enforce the host-only actions themselves (spec 2026-11-26 §7). */
    val hostUid: String = "",
    val tod: TruthOrDareState? = null,
    val spin: SpinState? = null,
    val spinQuestion: String? = null,
    val spinAnswer: String? = null,
    /** Uids of who wrote [spinQuestion] and [spinAnswer], so they can be reported; null from an older host. */
    val spinAskerUid: String? = null,
    val spinAnswererUid: String? = null,
    val cupPong: CupPongState? = null,
    val mostLikely: MostLikelyState? = null,
    val cardTexts: Map<String, Map<String, String>> = emptyMap(),
    /** The game plays a deck mix: labels read "MIX" (spec 2026-12-23-deck-mix). Older apps ignore the field. */
    val mixed: Boolean = false,
)

/**
 * A card's text in [language]: the host's, so every phone shows the same card; then this phone's own [library]; then
 * the host's in another language. Null when neither has the card.
 */
fun SessionState.cardText(cardId: String, language: String, library: ContentLibrary): String? {
    val sent = cardTexts[cardId]
    return sent?.get(language) ?: library.textOrNull(cardId, language) ?: sent?.let { it["en"] ?: it.values.firstOrNull() }
}

fun encodeSession(session: SessionState): String = OnlineJson.encodeToString(SessionState.serializer(), session)

fun decodeSession(json: String): SessionState = OnlineJson.decodeFromString(SessionState.serializer(), json)
