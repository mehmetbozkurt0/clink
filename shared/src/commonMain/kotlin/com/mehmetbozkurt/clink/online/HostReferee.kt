package com.mehmetbozkurt.clink.online

import com.mehmetbozkurt.clink.content.ContentLibrary
import com.mehmetbozkurt.clink.content.DeckChoice
import com.mehmetbozkurt.clink.content.displayLevel
import com.mehmetbozkurt.clink.content.isMix
import com.mehmetbozkurt.clink.game.GameId
import com.mehmetbozkurt.clink.game.cuppong.CupPongReducer
import com.mehmetbozkurt.clink.game.cuppong.CpAction
import com.mehmetbozkurt.clink.game.cuppong.CpPhase
import com.mehmetbozkurt.clink.game.cuppong.initialCupPongState
import com.mehmetbozkurt.clink.game.mostlikely.MlAction
import com.mehmetbozkurt.clink.game.mostlikely.MlPhase
import com.mehmetbozkurt.clink.game.mostlikely.MostLikelyReducer
import com.mehmetbozkurt.clink.game.mostlikely.initialMostLikelyState
import com.mehmetbozkurt.clink.game.spinthebottle.SpinAction
import com.mehmetbozkurt.clink.game.spinthebottle.SpinPhase
import com.mehmetbozkurt.clink.game.spinthebottle.SpinTheBottleReducer
import com.mehmetbozkurt.clink.game.spinthebottle.initialSpinState
import com.mehmetbozkurt.clink.game.truthordare.TodAction
import com.mehmetbozkurt.clink.game.truthordare.TodPhase
import com.mehmetbozkurt.clink.game.truthordare.TruthOrDareReducer
import com.mehmetbozkurt.clink.game.truthordare.initialTruthOrDareState
import kotlin.random.Random

/** Spin the Bottle's typed question and answer are short lines on a card. */
const val SPIN_TEXT_MAX_LENGTH = 200

/**
 * The rules engine on the host's phone (spec §10.1, §10.4): only it runs the game reducers. It accepts an action only
 * from the member whose turn it is (or whose role it is), moves past players who are offline, and returns the next
 * state to publish — or null when nothing changes. Pure, so it can move to a server later (§8).
 */
object HostReferee {

    /** A new game for [players] in seat order; for Cup Pong exactly the two match players. */
    fun start(
        game: GameId,
        /** The decks the cards come from (spec 2026-12-23-deck-mix); the session's level is their strongest. */
        decks: List<DeckChoice>,
        players: List<Member>,
        library: ContentLibrary,
        random: Random,
        seq: Int = 1,
        hostUid: String = "",
    ): SessionState {
        val level = decks.displayLevel()
        val mixed = decks.isMix
        val names = players.map { it.name }
        val uids = players.map { it.uid }
        return when (game) {
            GameId.TRUTH_OR_DARE -> SessionState(seq, game, level, uids, hostUid, mixed = mixed, tod = initialTruthOrDareState(names, decks, library))
            GameId.SPIN_THE_BOTTLE -> SessionState(seq, game, level, uids, hostUid, mixed = mixed, spin = initialSpinState(names, decks, library))
            GameId.CUP_PONG -> {
                require(players.size == 2) { "Cup Pong is 1v1" }
                SessionState(seq, game, level, uids, hostUid, mixed = mixed, cupPong = initialCupPongState(names, decks, library))
            }
            GameId.MOST_LIKELY_TO -> {
                require(players.size >= GameId.MOST_LIKELY_TO.minPlayers) { "$game needs ${GameId.MOST_LIKELY_TO.minPlayers} players" }
                SessionState(
                    seq, game, level, uids, hostUid, mixed = mixed,
                    mostLikely = initialMostLikelyState(names, decks, library, random, voting = true),
                )
            }
            // Never reached: LobbySession.startGame refuses a game that doesn't play online.
            GameId.NEVER_HAVE_I_EVER -> error("$game is not played online")
        }
    }

    fun apply(session: SessionState, uid: String, action: OnlineAction, random: Random): SessionState? {
        val seat = session.playerUids.indexOf(uid).takeIf { it >= 0 } ?: return null
        val next = when (action) {
            is OnlineAction.Tod -> todAction(session, seat, action.action, random)
            is OnlineAction.Spin -> spinAction(session, seat, action.action, random)
            is OnlineAction.AskQuestion -> askQuestion(session, seat, action.text)
            is OnlineAction.AnswerQuestion -> answerQuestion(session, seat, action.text, random)
            is OnlineAction.Throw -> throwBall(session, seat, action, random)
            is OnlineAction.MostLikely -> mostLikelyAction(session, seat, uid, action.action, random)
        }
        return next?.takeIf { it != session }?.copy(seq = session.seq + 1)
    }

    /**
     * The host hid [cardId] (spec 2026-12-23-hide-card): out of the running game, whoever's turn it is and even when the
     * host only watches. Not an [OnlineAction], so no member can ask for it.
     */
    fun hideCard(session: SessionState, cardId: String, random: Random): SessionState? {
        val next = session.copy(
            tod = session.tod?.let { TruthOrDareReducer.reduce(it, TodAction.Hide(cardId), random) },
            spin = session.spin?.let { SpinTheBottleReducer.reduce(it, SpinAction.Hide(cardId), random) },
            cupPong = session.cupPong?.let { CupPongReducer.reduce(it, CpAction.Hide(cardId), random) },
            mostLikely = session.mostLikely?.let { MostLikelyReducer.reduce(it, MlAction.Hide(cardId), random) },
        )
        return next.takeIf { it != session }?.copy(seq = session.seq + 1)
    }

    /**
     * A vote carries the sender's own seat, whatever seat they claimed; "show the result" and "pass" are the host's
     * alone, and the one-phone actions have no meaning online (spec 2026-11-26 §7).
     */
    private fun mostLikelyAction(session: SessionState, seat: Int, uid: String, action: MlAction, random: Random): SessionState? {
        val state = session.mostLikely ?: return null
        val allowed = when (action) {
            is MlAction.Vote -> action.copy(voter = seat)
            MlAction.Reveal, MlAction.Pass -> action.takeIf { uid == session.hostUid }
            MlAction.PenaltyDone -> action.takeIf { uid == session.hostUid || seat in (state.phase as? MlPhase.ShowingPenalty)?.picked.orEmpty() }
            MlAction.End -> action.takeIf { uid == session.hostUid }
            is MlAction.Pick, MlAction.WrongPerson, is MlAction.Hide -> null
        } ?: return null
        return session.copy(mostLikely = MostLikelyReducer.reduce(state, allowed, random))
    }

    /**
     * [session] with the text of every card it can show, so guests without a paid pack can read it (spec
     * 2026-12-01-clink-plus: the host's rights cover the room) and a phone with older or newer content shows the same
     * card. A card on screen is always the last one drawn from one of the decks, so those are the only ones sent.
     */
    fun withCardTexts(session: SessionState, library: ContentLibrary): SessionState {
        val decks = listOfNotNull(
            session.tod?.truthDeck, session.tod?.dareDeck, session.tod?.penaltyDeck,
            session.spin?.penaltyDeck,
            session.cupPong?.penaltyDeck,
            session.mostLikely?.promptDeck, session.mostLikely?.penaltyDeck,
        )
        val texts = decks.mapNotNull { it.last }
            .mapNotNull { id -> library.cardText(id)?.let { id to it } }.toMap()
        return if (texts == session.cardTexts) session else session.copy(cardTexts = texts)
    }

    /**
     * Moves the game past a player who has to act but is offline (spec §5.2: they are skipped). Truth or Dare and Spin
     * go on with the next online player; a Cup Pong match waits for its thrower ([isPaused]).
     */
    fun skipOffline(session: SessionState, online: Set<String>, random: Random): SessionState? {
        if (session.playerUids.none { it in online }) return null
        var next = session
        repeat(session.playerUids.size * 3) {
            val moved = skipOnce(next, online, random) ?: return@repeat
            next = moved
        }
        // Last, and only between rounds: the skipping above is what closes an open round, and the circle may only
        // change once it has (see [syncAbsentSeats]).
        next = next.syncAbsentSeats(online)
        return next.takeIf { it != session }?.copy(seq = session.seq + 1)
    }

    /**
     * Spin the Bottle's circle is drawn from the players who are there, so the seats of the ones who are not have to
     * travel with the state: a member may only redraw from what the host published, never from its own view of who is
     * online, or two phones would show the bottle pointing at different people.
     *
     * Only between rounds. [SpinState.lastAngle] is stored in the circle that existed when the bottle was spun, so
     * re-laying the circle out mid-round would leave the bottle pointing at a different name than the one the host
     * picked — and a player whose round is open would watch the names slide away while they answer. A drop that the
     * round does depend on is closed by [skipOnce] first, and the circle follows on that same pass.
     */
    private fun SessionState.syncAbsentSeats(online: Set<String>): SessionState {
        val spin = spin?.takeIf { it.phase is SpinPhase.ReadyToSpin } ?: return this
        val absent = playerUids.indices.filter { playerUids[it] !in online }.toSet()
        return if (spin.absentSeats == absent) this else copy(spin = spin.copy(absentSeats = absent))
    }

    private fun skipOnce(session: SessionState, online: Set<String>, random: Random): SessionState? {
        fun offline(seat: Int) = session.playerUids[seat] !in online
        session.tod?.let { tod ->
            if (!offline(tod.currentPlayer)) return null
            return when (tod.phase) {
                TodPhase.Choosing -> session.copy(tod = tod.copy(currentPlayer = nextOnline(session, tod.currentPlayer, online)))
                is TodPhase.ShowingCard -> session.copy(tod = TruthOrDareReducer.reduce(tod, TodAction.Done, random))
                is TodPhase.ShowingPenalty -> session.copy(tod = TruthOrDareReducer.reduce(tod, TodAction.PenaltyDone, random))
            }
        }
        session.spin?.let { spin ->
            return when (val phase = spin.phase) {
                is SpinPhase.ReadyToSpin ->
                    if (offline(spin.spinner)) session.copy(spin = spin.copy(spinner = nextOnline(session, spin.spinner, online))) else null
                // Whoever of the two is gone, the round can't finish: it ends as answered, like a skipped turn.
                is SpinPhase.Asking ->
                    if (offline(phase.asker) || offline(phase.answerer)) {
                        session.copy(spin = SpinTheBottleReducer.reduce(spin, SpinAction.Answered, random), spinQuestion = null, spinAnswer = null)
                    } else {
                        null
                    }
                is SpinPhase.ShowingPenalty ->
                    if (offline(phase.answerer)) session.copy(spin = SpinTheBottleReducer.reduce(spin, SpinAction.PenaltyDone, random)) else null
            }
        }
        session.mostLikely?.let { ml ->
            val seats = session.playerUids.indices.filter { !offline(it) }.toSet()
            return when (val phase = ml.phase) {
                // Nobody left to wait for: the round opens with the votes it has (spec 2026-11-26 §6).
                is MlPhase.Voting -> if (ml.allVoted(seats)) session.copy(mostLikely = MostLikelyReducer.reduce(ml, MlAction.Reveal, random)) else null
                // Nobody present has to take it, so it does not hold the room up.
                is MlPhase.ShowingPenalty ->
                    if (phase.picked.none { it in seats }) session.copy(mostLikely = MostLikelyReducer.reduce(ml, MlAction.PenaltyDone, random)) else null
                else -> null
            }
        }
        return null
    }

    private fun nextOnline(session: SessionState, from: Int, online: Set<String>): Int {
        val n = session.playerUids.size
        return (1..n).map { (from + it) % n }.firstOrNull { session.playerUids[it] in online } ?: from
    }

    private fun todAction(session: SessionState, seat: Int, action: TodAction, random: Random): SessionState? {
        val tod = session.tod ?: return null
        if (seat != tod.currentPlayer || action is TodAction.Hide) return null
        return session.copy(tod = TruthOrDareReducer.reduce(tod, action, random))
    }

    private fun spinAction(session: SessionState, seat: Int, action: SpinAction, random: Random): SessionState? {
        val spin = session.spin ?: return null
        val allowed = when (val phase = spin.phase) {
            is SpinPhase.ReadyToSpin -> action == SpinAction.Spin && seat == spin.spinner
            // Online the answer is typed (AnswerQuestion); refusing works with or without a question.
            is SpinPhase.Asking -> action == SpinAction.Refuse && seat == phase.answerer
            is SpinPhase.ShowingPenalty -> action == SpinAction.PenaltyDone && seat == phase.answerer
        }
        if (!allowed) return null
        val next = session.copy(spin = SpinTheBottleReducer.reduce(spin, action, random))
        return if (action == SpinAction.Spin) next.copy(spinQuestion = null, spinAnswer = null) else next
    }

    private fun askQuestion(session: SessionState, seat: Int, text: String): SessionState? {
        val phase = session.spin?.phase as? SpinPhase.Asking ?: return null
        val question = text.trim().take(SPIN_TEXT_MAX_LENGTH)
        if (seat != phase.asker || session.spinQuestion != null || question.isEmpty()) return null
        return session.copy(
            spinQuestion = question,
            spinAskerUid = session.playerUids.getOrNull(phase.asker),
            spinAnswererUid = session.playerUids.getOrNull(phase.answerer),
        )
    }

    private fun answerQuestion(session: SessionState, seat: Int, text: String, random: Random): SessionState? {
        val spin = session.spin ?: return null
        val phase = spin.phase as? SpinPhase.Asking ?: return null
        val answer = text.trim().take(SPIN_TEXT_MAX_LENGTH)
        if (seat != phase.answerer || session.spinQuestion == null || answer.isEmpty()) return null
        return session.copy(spin = SpinTheBottleReducer.reduce(spin, SpinAction.Answered, random), spinAnswer = answer)
    }

    private fun throwBall(session: SessionState, seat: Int, action: OnlineAction.Throw, random: Random): SessionState? {
        val match = session.cupPong ?: return null
        if (match.phase != CpPhase.Aiming || seat != match.thrower) return null
        return session.copy(cupPong = CupPongReducer.reduce(match, CpAction.Throw(action.input), random))
    }
}

/** A Cup Pong match waits while its thrower is offline (1v1: there is no one to skip to). */
fun isPaused(session: SessionState, online: Set<String>): Boolean {
    val match = session.cupPong ?: return false
    return match.phase == CpPhase.Aiming && session.playerUids[match.thrower] !in online
}
