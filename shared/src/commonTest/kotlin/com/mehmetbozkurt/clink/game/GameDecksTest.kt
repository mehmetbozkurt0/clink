package com.mehmetbozkurt.clink.game

import com.mehmetbozkurt.clink.content.Access
import com.mehmetbozkurt.clink.content.CardType
import com.mehmetbozkurt.clink.content.ContentLibrary
import com.mehmetbozkurt.clink.content.DeckChoice
import com.mehmetbozkurt.clink.content.Level
import com.mehmetbozkurt.clink.game.cuppong.CpAction
import com.mehmetbozkurt.clink.game.cuppong.CpPhase
import com.mehmetbozkurt.clink.game.cuppong.CupPongPhysics
import com.mehmetbozkurt.clink.game.cuppong.CupPongReducer
import com.mehmetbozkurt.clink.game.cuppong.CupPongState
import com.mehmetbozkurt.clink.game.cuppong.aimAt
import com.mehmetbozkurt.clink.game.cuppong.hideableCard
import com.mehmetbozkurt.clink.game.cuppong.initialCupPongState
import com.mehmetbozkurt.clink.game.mostlikely.MlAction
import com.mehmetbozkurt.clink.game.mostlikely.MlPhase
import com.mehmetbozkurt.clink.game.mostlikely.MostLikelyReducer
import com.mehmetbozkurt.clink.game.mostlikely.MostLikelyState
import com.mehmetbozkurt.clink.game.mostlikely.hideableCard
import com.mehmetbozkurt.clink.game.mostlikely.initialMostLikelyState
import com.mehmetbozkurt.clink.game.neverhaveiever.NeverAction
import com.mehmetbozkurt.clink.game.neverhaveiever.NeverHaveIEverReducer
import com.mehmetbozkurt.clink.game.neverhaveiever.NeverHaveIEverState
import com.mehmetbozkurt.clink.game.neverhaveiever.hideableCard
import com.mehmetbozkurt.clink.game.neverhaveiever.initialNeverHaveIEverState
import com.mehmetbozkurt.clink.game.spinthebottle.SpinAction
import com.mehmetbozkurt.clink.game.spinthebottle.SpinPhase
import com.mehmetbozkurt.clink.game.spinthebottle.SpinState
import com.mehmetbozkurt.clink.game.spinthebottle.SpinTheBottleReducer
import com.mehmetbozkurt.clink.game.spinthebottle.hideableCard
import com.mehmetbozkurt.clink.game.spinthebottle.initialSpinState
import com.mehmetbozkurt.clink.game.truthordare.TodAction
import com.mehmetbozkurt.clink.game.truthordare.TodPhase
import com.mehmetbozkurt.clink.game.truthordare.TruthOrDareReducer
import com.mehmetbozkurt.clink.game.truthordare.TruthOrDareState
import com.mehmetbozkurt.clink.game.truthordare.hideableCard
import com.mehmetbozkurt.clink.game.truthordare.initialTruthOrDareState
import com.mehmetbozkurt.clink.night.NightStat
import com.mehmetbozkurt.clink.night.nightCounts
import com.mehmetbozkurt.clink.testing.deckOf
import com.mehmetbozkurt.clink.testing.pack
import com.mehmetbozkurt.clink.testing.theme
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Every game with a theme or a mix, hiding a card, and what each step adds to the night. */
class GameDecksTest {
    private val players = listOf("Ann", "Bob", "Cem")
    private val random = Random(0)
    private val casual = listOf(DeckChoice(Level.CASUAL))

    private val types = listOf(CardType.TRUTH to "t", CardType.DARE to "d", CardType.PENALTY to "p", CardType.MOST_LIKELY to "m", CardType.NEVER_HAVE_I_EVER to "n")
    private val library = ContentLibrary(
        types.flatMap { (type, p) ->
            listOf(
                pack("$p-c", type, "${p}1", "${p}2"),
                pack("$p-h", type, "${p}h", level = Level.HARD),
                pack("$p-o", type, "${p}o", level = Level.HARD, access = Access.THEME, theme = "office"),
            )
        } + pack("t-x", CardType.MOST_LIKELY, "mx", level = Level.HARD, access = Access.THEME, theme = "x"),
    )
    private val empty = ContentLibrary(emptyList())

    /** The cards each game would draw with [decks]. */
    private fun cards(vararg decks: DeckChoice): Set<String> {
        val list = decks.toList()
        val tod = initialTruthOrDareState(players, list, library)
        val most = initialMostLikelyState(players, list, library, random)
        val spin = initialSpinState(players, list, library)
        assertEquals(tod.penaltyDeck, spin.penaltyDeck)
        assertEquals(tod.penaltyDeck, initialCupPongState(players.take(2), list, library).penaltyDeck)
        val never = initialNeverHaveIEverState(list, library, random)
        assertEquals(setOf(tod.level), setOf(most.level, spin.level, never.level))
        return (tod.truthDeck.all + tod.dareDeck.all + tod.penaltyDeck.all + most.promptDeck.all + most.penaltyDeck.all + never.deck.all).toSet()
    }

    @Test
    fun aThemePlaysOnlyItsCards() {
        assertEquals(setOf("to", "do", "po", "mo", "no"), cards(DeckChoice(Level.HARD, "office")))
        assertEquals(setOf("th", "dh", "ph", "mh", "nh"), cards(DeckChoice(Level.HARD)))
    }

    @Test
    fun aMixPlaysAllItsDecksAtTheStrongestLevel() {
        assertEquals(types.flatMap { (_, p) -> listOf("${p}1", "${p}2", "${p}h") }.toSet(), cards(casual.single(), DeckChoice(Level.HARD)))
        assertEquals(Level.HARD, initialTruthOrDareState(players, casual + DeckChoice(Level.HARD), library).level)
        val most = initialMostLikelyState(players, listOf(DeckChoice(Level.HARD), DeckChoice(Level.HARD, "x")), library, random)
        assertEquals(listOf("ph"), most.penaltyDeck.all)
    }

    // Truth or Dare

    private val tod = initialTruthOrDareState(players, casual, library).copy(currentPlayer = 1)
    private fun TruthOrDareState.after(action: TodAction) = TruthOrDareReducer.reduce(this, action, random)

    @Test
    fun hidingInTruthOrDare() {
        val card = tod.copy(phase = TodPhase.ShowingCard(CardType.TRUTH, "t1"))
        val hidden = card.after(TodAction.Hide("t1"))
        assertEquals(TodPhase.ShowingCard(CardType.TRUTH, "t2"), hidden.phase)
        assertEquals(listOf("t2"), hidden.truthDeck.all)
        assertEquals(1, hidden.currentPlayer)
        val penalty = tod.copy(phase = TodPhase.ShowingPenalty("p1")).after(TodAction.Hide("p1"))
        assertEquals(TodPhase.ShowingPenalty("p2") to 1, penalty.phase to penalty.currentPlayer)
        val other = card.after(TodAction.Hide("t2"))
        assertEquals(card.phase to listOf("t1"), other.phase to other.truthDeck.all)
        assertNull(other.hideableCard())
        assertNull(tod.hideableCard())
        assertEquals("t1", card.hideableCard())
    }

    @Test
    fun theNightCountsTruthOrDare() {
        fun counts(state: TruthOrDareState, action: TodAction) = nightCounts(state, state.after(action))
        fun showing(type: CardType, id: String) = tod.copy(phase = TodPhase.ShowingCard(type, id))
        val dare = showing(CardType.DARE, "d1")
        val passed = mapOf(NightStat.PASS to mapOf("Bob" to 1))
        assertEquals(mapOf(NightStat.DARE to mapOf("Bob" to 1)), counts(dare, TodAction.Done))
        assertEquals(mapOf(NightStat.TRUTH to mapOf("Bob" to 1)), counts(showing(CardType.TRUTH, "t1"), TodAction.Done))
        assertEquals(passed, counts(dare, TodAction.Refuse))
        assertEquals(passed, counts(dare.copy(penaltyDeck = deckOf()), TodAction.Refuse))
        assertEquals(emptyMap(), counts(dare, TodAction.Hide("d1")))
        assertEquals(emptyMap(), counts(tod, TodAction.Pick(CardType.DARE)))
        assertEquals(emptyMap(), counts(tod.copy(phase = TodPhase.ShowingPenalty("p1")), TodAction.PenaltyDone))
    }

    // Spin the Bottle

    private val asking = initialSpinState(players, casual, library).copy(phase = SpinPhase.Asking(0, 1))
    private fun SpinState.after(action: SpinAction) = SpinTheBottleReducer.reduce(this, action, random)

    @Test
    fun hidingInSpinTheBottle() {
        assertNull(asking.hideableCard())
        assertEquals(SpinPhase.ShowingPenalty(1, "p2"), asking.copy(phase = SpinPhase.ShowingPenalty(1, "p1")).after(SpinAction.Hide("p1")).phase)
    }

    @Test
    fun theNightCountsSpinTheBottle() {
        val passed = mapOf(NightStat.PASS to mapOf("Bob" to 1))
        assertEquals(passed, nightCounts(asking, asking.after(SpinAction.Refuse)))
        val noPenalties = asking.copy(penaltyDeck = deckOf())
        assertEquals(passed, nightCounts(noPenalties, noPenalties.after(SpinAction.Refuse)))
        assertEquals(emptyMap(), nightCounts(asking, asking.after(SpinAction.Answered)))
    }

    // Most Likely To

    private val prompt = initialMostLikelyState(players, casual, library, random).copy(phase = MlPhase.ShowingPrompt("m1"), picks = listOf(0, 2, 0))
    private fun MostLikelyState.after(action: MlAction) = MostLikelyReducer.reduce(this, action, random)

    @Test
    fun hidingInMostLikely() {
        val hidden = prompt.after(MlAction.Hide("m1"))
        assertEquals(MlPhase.ShowingPrompt("m2") to prompt.picks, hidden.phase to hidden.picks)
        val voting = prompt.copy(phase = MlPhase.Voting("m1", listOf(1, null, 0)), voting = true)
        assertEquals(MlPhase.Voting("m2", listOf(null, null, null)), voting.after(MlAction.Hide("m1")).phase)
        val penalty = MlPhase.ShowingPenalty(listOf(1), "m1", "p1", listOf(0, 2, 1))
        val replaced = prompt.copy(phase = penalty).after(MlAction.Hide("p1"))
        assertEquals(penalty.copy(cardId = "p2") to prompt.picks, replaced.phase to replaced.picks)
    }

    @Test
    fun theNightCountsMostLikely() {
        fun picked(vararg counts: Pair<String, Int>) = mapOf(NightStat.PICKED to counts.toMap())
        val bob = prompt.after(MlAction.Pick(1))
        assertEquals(picked("Bob" to 1), nightCounts(prompt, bob))
        assertEquals(picked("Bob" to -1), nightCounts(bob, bob.after(MlAction.WrongPerson)))
        assertEquals(emptyMap(), nightCounts(prompt, prompt.after(MlAction.Pass)))
        val pair = initialMostLikelyState(players.take(2), casual, library, random, voting = true)
            .copy(phase = MlPhase.Voting("m1", listOf(1, null)))
        assertEquals(picked("Ann" to 1, "Bob" to 1), nightCounts(pair, pair.after(MlAction.Vote(1, 0, "m1"))))
    }

    // Cup Pong

    private val pong = initialCupPongState(players.take(2), casual, library)
    private fun CupPongState.after(action: CpAction) = CupPongReducer.reduce(this, action, random)

    @Test
    fun hidingInCupPong() {
        val over = pong.copy(phase = CpPhase.MatchOver(0, 1, "p1"))
        assertEquals(CpPhase.MatchOver(0, 1, "p2"), over.after(CpAction.Hide("p1")).phase)
        assertNull(pong.copy(phase = CpPhase.MatchOver(0, 1, null)).hideableCard())
    }

    @Test
    fun theNightCountsTheWinnerOnce() {
        val hit = CpAction.Throw(aimAt(CupPongPhysics.cups[2]))
        assertEquals(emptyMap(), nightCounts(pong, pong.after(hit)))
        val last = pong.copy(cups = listOf(CupPongPhysics.ALL_CUPS, setOf(2)))
        val over = last.after(hit)
        assertEquals(mapOf(NightStat.PONG_WIN to mapOf("Ann" to 1)), nightCounts(last, over))
        val card = (over.phase as CpPhase.MatchOver).penaltyCardId!!
        assertEquals(emptyMap(), nightCounts(over, over.after(CpAction.Hide(card))))
    }

    // Never Have I Ever

    @Test
    fun hidingInNeverHaveIEver() {
        val state = NeverHaveIEverState(Level.CASUAL, deckOf("n1", "n2").copy(remaining = listOf("n2"), last = "n1"), "n1")
        val hidden = NeverHaveIEverReducer.reduce(state, NeverAction.Hide("n1"), random)
        assertEquals("n2" to listOf("n2"), hidden.cardId to hidden.deck.all)
        assertNull(initialNeverHaveIEverState(casual, empty, random).hideableCard())
    }
}
