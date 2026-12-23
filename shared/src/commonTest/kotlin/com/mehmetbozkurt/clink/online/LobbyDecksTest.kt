package com.mehmetbozkurt.clink.online

import com.mehmetbozkurt.clink.content.Access
import com.mehmetbozkurt.clink.content.Card
import com.mehmetbozkurt.clink.content.CardType
import com.mehmetbozkurt.clink.content.ContentLibrary
import com.mehmetbozkurt.clink.content.CustomDeck
import com.mehmetbozkurt.clink.content.DeckChoice
import com.mehmetbozkurt.clink.content.Level
import com.mehmetbozkurt.clink.content.Pack
import com.mehmetbozkurt.clink.game.GameId
import com.mehmetbozkurt.clink.game.mostlikely.MlAction
import com.mehmetbozkurt.clink.game.mostlikely.MlPhase
import com.mehmetbozkurt.clink.game.spinthebottle.SpinAction
import com.mehmetbozkurt.clink.game.truthordare.TodAction
import com.mehmetbozkurt.clink.game.truthordare.TodPhase
import com.mehmetbozkurt.clink.night.NightCounts
import com.mehmetbozkurt.clink.night.NightStat
import com.mehmetbozkurt.clink.purchase.Entitlements
import com.mehmetbozkurt.clink.testing.customDeck
import com.mehmetbozkurt.clink.testing.pack
import com.mehmetbozkurt.clink.testing.plus
import com.mehmetbozkurt.clink.testing.theme
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

/** Decks in a lobby: themes, mixes, the room's pool of users' decks, hiding a card and the host's night counts. */
class LobbyDecksTest {
    private val base = listOf(Level.CASUAL to "c", Level.HARD to "h").flatMap { (level, p) ->
        listOf(CardType.TRUTH to "t", CardType.DARE to "d", CardType.PENALTY to "p", CardType.MOST_LIKELY to "m")
            .map { (type, t) -> pack("$t$p", type, "$t${p}1", "$t${p}2", level = level) }
    }
    private val office = listOf(CardType.TRUTH, CardType.DARE, CardType.PENALTY)
        .map { pack("o-$it", it, "o-$it-1", "o-$it-2", level = Level.HARD, access = Access.THEME, theme = "office") }
    private val library = ContentLibrary(base + office)

    private val casual = DeckChoice(Level.CASUAL)
    private val hard = DeckChoice(Level.HARD)
    private val hardOffice = DeckChoice(Level.HARD, "office")
    private val tod = GameId.TRUTH_OR_DARE

    private val host = Member("a", "Ann", "cat", 1)
    private val bob = Member("b", "Bob", "dog", 2)
    private val cem = Member("c", "Cem", "fish", 3)

    private val repo = FakeLobbyRepository()
    private val night = mutableListOf<NightCounts>()
    private val ticks = MutableSharedFlow<Unit>(extraBufferCapacity = 8)

    /** The decks the server holds as approved, by id. */
    private val approved = mutableMapOf<String, CustomDeck>()

    private fun TestScope.launcher(rights: Entitlements = Entitlements.NONE, onNight: (NightCounts) -> Unit = { night += it }) = LobbyLauncher(
        repo, { library }, Random(3), CoroutineScope(coroutineContext + Job()), clock = { 10_000L }, newCode = { "ABC234" }, ticks = ticks,
        entitlements = { rights }, onNight = onNight,
        loadDeck = { id -> if (id == "broken") error("offline") else approved[id] },
    )

    private suspend fun TestScope.open(vararg decks: DeckChoice, game: GameId = tod, rights: Entitlements = Entitlements.NONE): LobbySession =
        assertNotNull(launcher(rights).create(host, game, decks.toList())).also { advanceUntilIdle() }

    private suspend fun TestScope.join(member: Member, onNight: (NightCounts) -> Unit = {}): LobbySession =
        assertIs<JoinResult.Joined>(launcher(onNight = onNight).join("ABC234", member)).session.also { advanceUntilIdle() }

    private suspend fun TestScope.start(session: LobbySession) {
        assertTrue(session.startGame())
        advanceUntilIdle()
    }

    private suspend fun TestScope.act(session: LobbySession, action: TodAction) {
        session.send(OnlineAction.Tod(action))
        advanceUntilIdle()
    }

    private val LobbySession.meta get() = repo.meta(lobbyId)!!
    private val LobbySession.game get() = repo.session(lobbyId)!!
    private fun LobbySession.shown() = assertIs<TodPhase.ShowingCard>(game.tod!!.phase).cardId

    // Themes and mixes

    @Test
    fun aThemedLobbyPlaysTheThemeAndSendsItsTexts() = runTest {
        val session = open(hardOffice)
        assertEquals("office", session.meta.theme)
        assertEquals("office", repo.resolve("ABC234")?.theme)
        join(bob)
        start(session)
        assertEquals(listOf("o-TRUTH-1", "o-TRUTH-2"), session.game.tod!!.truthDeck.all)
        assertEquals(emptyMap(), session.game.cardTexts)
        act(session, TodAction.Pick(CardType.TRUTH))
        assertEquals(mapOf("tr" to "${session.shown()} tr", "en" to session.shown()), session.game.cardTexts.getValue(session.shown()))
    }

    @Test
    fun everyPhoneShowsTheHostsText() = runTest {
        val session = open(casual)
        join(bob)
        start(session)
        act(session, TodAction.Pick(CardType.TRUTH))
        val card = session.shown()
        // Bob's phone has an older text of the same free card, and a language the host's content doesn't have.
        val older = ContentLibrary(listOf(Pack("tc", CardType.TRUTH, Level.CASUAL, Access.FREE, listOf(Card(card, mapOf("tr" to "old", "en" to "old", "fr" to "vieux"))))))
        assertEquals("$card tr", session.game.cardText(card, "tr", older))
        assertEquals("vieux", session.game.cardText(card, "fr", older))
        assertEquals(card, session.game.cardText(card, "fr", ContentLibrary(emptyList())))
        assertEquals("old", session.game.copy(cardTexts = emptyMap()).cardText(card, "en", older))
        assertNull(session.game.cardText("unknown", "en", older))
    }

    @Test
    fun aBaseLevelClearsTheTheme() = runTest {
        val session = open(hardOffice)
        session.setGame(GameId.SPIN_THE_BOTTLE, listOf(casual))
        assertNull(session.meta.theme)
        session.setGame(tod, emptyList())
        assertEquals(GameId.SPIN_THE_BOTTLE to listOf(casual), session.meta.game to session.meta.decks)
    }

    @Test
    fun aMixHasNoSingleTheme() = runTest {
        val meta = open(hard, hardOffice).meta
        assertEquals(listOf(hard, hardOffice), meta.decks)
        assertEquals(Level.HARD to null, meta.level to meta.theme)
    }

    @Test
    fun anOlderHostsLobbyHasOneDeck() {
        val meta = LobbyMeta("a", "ABC234", tod, Level.SPICY, LobbyStatus.LOBBY, hostOnline = true, hostSeenAt = null, theme = "office")
        assertEquals(listOf(DeckChoice(Level.SPICY, "office")), meta.decks)
        val session = decodeSession("""{"seq":1,"game":"TRUTH_OR_DARE","level":"CASUAL","playerUids":["a"],"later":1}""")
        assertFalse(session.mixed)
        assertEquals(emptyMap(), session.cardTexts)
    }

    @Test
    fun aMixNeedsPlusWhenTheGameStarts() = runTest {
        val session = open(casual, hard)
        join(bob)
        start(session)
        assertEquals(listOf(casual), session.meta.decks)
        assertFalse(session.game.mixed)
    }

    @Test
    fun aMixPlaysWithPlus() = runTest {
        val session = open(casual, hard, rights = plus())
        join(bob)
        start(session)
        assertTrue(session.game.mixed)
        assertEquals(Level.HARD, session.game.level)
    }

    // The room's pool

    private val deck = customDeck("d1", CardType.TRUTH, CardType.DARE, CardType.PENALTY).also { approved[it.id] = it }

    @Test
    fun aMembersDeckIsInEveryonesPool() = runTest {
        val session = open(casual)
        val member = join(bob)
        for (id in listOf("d1", "unapproved", "broken")) member.addDeck(id)
        advanceUntilIdle()
        assertEquals(listOf(PoolDeck(deck, "b")), session.pool.value)
        assertEquals(listOf(PoolDeck(deck, "b")), member.pool.value)
    }

    @Test
    fun membersTakeOutOnlyTheirOwnDecks() = runTest {
        val session = open(casual)
        val member = join(bob)
        val other = join(cem)
        member.addDeck("d1")
        advanceUntilIdle()
        other.removeDeck(other.pool.value.single())
        advanceUntilIdle()
        assertEquals(1, session.pool.value.size)
        session.removeDeck(session.pool.value.single())
        advanceUntilIdle()
        assertEquals(emptyList(), member.pool.value)
    }

    @Test
    fun aChosenDeckThatLeavesIsNoLongerChosen() = runTest {
        val session = open(casual, rights = plus())
        for ((chosen, left) in listOf(listOf(deck.choice) to listOf(hard), listOf(casual, deck.choice) to listOf(casual))) {
            session.addDeck("d1")
            advanceUntilIdle()
            session.setGame(tod, chosen)
            advanceUntilIdle()
            session.removeDeck(session.pool.value.single())
            advanceUntilIdle()
            assertEquals(left, session.meta.decks)
        }
    }

    /** A room of two playing the deck d1, its host without Clink+. */
    private suspend fun TestScope.roomWithDeck(): LobbySession {
        val session = open(casual)
        join(bob).addDeck("d1")
        advanceUntilIdle()
        session.setGame(tod, listOf(deck.choice))
        advanceUntilIdle()
        return session
    }

    @Test
    fun aHostWithoutPlusPlaysARoomDeck() = runTest {
        val session = roomWithDeck()
        start(session)
        assertEquals(deck.cards.filter { it.type == CardType.TRUTH }.map { it.id }, session.game.tod!!.truthDeck.all)
        act(session, TodAction.Pick(CardType.TRUTH))
        assertEquals(deck.cards.single { it.id == session.shown() }.text, session.game.cardTexts.getValue(session.shown())["en"])
    }

    @Test
    fun aDeckThatLostItsApprovalDoesNotPlay() = runTest {
        val session = roomWithDeck()
        approved.clear()
        start(session)
        assertEquals(listOf(hard), session.meta.decks)
        assertEquals(listOf("th1", "th2"), session.game.tod!!.truthDeck.all)
    }

    @Test
    fun aRunningGameKeepsItsDeck() = runTest {
        val session = roomWithDeck()
        start(session)
        session.removeDeck(session.pool.value.single())
        advanceUntilIdle()
        act(session, TodAction.Pick(CardType.DARE))
        assertTrue(session.shown() in session.game.cardTexts)
        assertEquals(LobbyStatus.PLAYING, session.meta.status)
    }

    // Hiding a card

    @Test
    fun onlyTheHostHidesACard() = runTest {
        val session = open(hardOffice)
        val member = join(bob)
        start(session)
        act(session, TodAction.Pick(CardType.TRUTH))
        val before = session.game
        val card = session.shown()
        member.hideCard(card)
        act(member, TodAction.Hide(card))
        act(session, TodAction.Hide(card))
        assertEquals(before, session.game)
        session.hideCard("unknown")
        advanceUntilIdle()
        assertEquals(before, session.game)
        session.hideCard(card)
        advanceUntilIdle()
        assertNotEquals(card, session.shown())
        assertEquals(before.seq + 1, session.game.seq)
        assertEquals(setOf(session.shown()), session.game.cardTexts.keys)
    }

    @Test
    fun noGameTakesHidingFromAPlayer() {
        val members = listOf(host, bob, cem)
        fun start(game: GameId) = HostReferee.start(game, listOf(casual), members, library, Random(1), hostUid = "a")
        for (uid in listOf("a", "b")) {
            assertNull(HostReferee.apply(start(GameId.SPIN_THE_BOTTLE), uid, OnlineAction.Spin(SpinAction.Hide("pc1")), Random(1)))
            assertNull(HostReferee.apply(start(GameId.MOST_LIKELY_TO), uid, OnlineAction.MostLikely(MlAction.Hide("mc1")), Random(1)))
        }
    }

    // The night

    private fun counted() = night.filter { it.isNotEmpty() }

    @Test
    fun theHostCountsWhatMembersDo() = runTest {
        val session = open(casual)
        val onMember = mutableListOf<NightCounts>()
        val member = join(bob) { onMember += it }
        start(session)
        act(session, TodAction.Pick(CardType.TRUTH))
        act(session, TodAction.Done)
        act(member, TodAction.Pick(CardType.DARE))
        act(member, TodAction.Done)
        assertEquals(listOf(mapOf(NightStat.TRUTH to mapOf("Ann" to 1)), mapOf(NightStat.DARE to mapOf("Bob" to 1))), counted())
        assertEquals(emptyList(), onMember)
    }

    @Test
    fun aSkippedTurnCountsForNobody() = runTest {
        val session = open(casual)
        val member = join(bob)
        join(cem)
        start(session)
        act(session, TodAction.Pick(CardType.TRUTH))
        act(session, TodAction.Done)
        act(member, TodAction.Pick(CardType.DARE))
        val before = counted()
        repo.setOnline(session.lobbyId, "b", false)
        advanceUntilIdle()
        assertEquals(2, session.game.tod!!.currentPlayer)
        assertEquals(before, counted())
    }

    @Test
    fun aVoteClosedBySomeoneLeavingCountsOnce() = runTest {
        val session = open(casual, game = GameId.MOST_LIKELY_TO)
        val member = join(bob)
        join(cem)
        start(session)
        val prompt = assertIs<MlPhase.Voting>(session.game.mostLikely!!.phase).cardId
        session.send(OnlineAction.MostLikely(MlAction.Vote(0, 1, prompt)))
        member.send(OnlineAction.MostLikely(MlAction.Vote(1, 1, prompt)))
        advanceUntilIdle()
        assertEquals(emptyList(), counted())
        repo.setOnline(session.lobbyId, "c", false)
        advanceUntilIdle()
        assertIs<MlPhase.ShowingPenalty>(session.game.mostLikely!!.phase)
        assertEquals(listOf(mapOf(NightStat.PICKED to mapOf("Bob" to 1))), counted())
    }
}
