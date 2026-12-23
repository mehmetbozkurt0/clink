package com.mehmetbozkurt.clink.online

import com.mehmetbozkurt.clink.content.ContentLibrary
import com.mehmetbozkurt.clink.content.CustomDeck
import com.mehmetbozkurt.clink.content.DeckChoice
import com.mehmetbozkurt.clink.content.displayLevel
import com.mehmetbozkurt.clink.content.isCustom
import com.mehmetbozkurt.clink.core.systemNow
import com.mehmetbozkurt.clink.game.GameId
import com.mehmetbozkurt.clink.night.NightCounts
import com.mehmetbozkurt.clink.night.nightCounts
import com.mehmetbozkurt.clink.purchase.Entitlements
import com.mehmetbozkurt.clink.purchase.cleanDecks
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.random.Random

/** Why this phone is out of the lobby. [TIMED_OUT]: the host's own outage lasted too long, so its lobby closed. */
enum class LobbyExit { LEFT, CLOSED, REMOVED, TIMED_OUT }

sealed interface JoinResult {
    data class Joined(val session: LobbySession) : JoinResult
    data object NotFound : JoinResult
    data object Refused : JoinResult
    data object Full : JoinResult
    data object Failed : JoinResult
}

/** What a code leads to, before joining. [Failed]: no answer from the database (no connection). */
sealed interface Peek {
    data class Found(val info: CodeInfo) : Peek
    data object NotFound : Peek
    data object Failed : Peek
}

private const val CODE_ATTEMPTS = 5
private const val WRITE_TIMEOUT_MILLIS = 10_000L

/** How long a close that found no connection keeps waiting for one before giving up on this phone. */
private const val CLOSE_WAIT_MILLIS = 60_000L

/** A dropped connection shows the offline banner only after this long, so a blip doesn't flash it. */
const val OFFLINE_BANNER_DELAY_MILLIS = 2_000L

/**
 * Nudges a lobby to look at its members' heartbeats again. A member going quiet changes nothing in the lobby's data,
 * so without this nobody would notice until the next write. Injected, so a test can drive it instead of waiting.
 */
fun heartbeatTicks(): Flow<Unit> = flow {
    while (true) {
        delay(MEMBER_HEARTBEAT_MILLIS)
        emit(Unit)
    }
}

/** Opens and joins lobbies; [active] is the lobby this phone is in, if any. */
class LobbyLauncher(
    private val repo: LobbyRepository,
    private val library: () -> ContentLibrary,
    private val random: Random,
    private val scope: CoroutineScope,
    private val clock: () -> Long = ::systemNow,
    private val newCode: () -> String = { RoomCode.generate(random) },
    private val ticks: Flow<Unit> = heartbeatTicks(),
    /** The host's rights when a game starts: a deck mix keeps only the decks they may still play. */
    private val entitlements: () -> Entitlements = { Entitlements.NONE },
    /** Takes what happens in the games this phone hosts, for its night summary. */
    private val onNight: (NightCounts) -> Unit = {},
    /** An approved deck by id, for the room's pool (spec 2026-12-23-custom-decks); null when it isn't one. */
    private val loadDeck: suspend (String) -> CustomDeck? = { null },
) {
    private val _active = MutableStateFlow<LobbySession?>(null)
    val active: StateFlow<LobbySession?> = _active.asStateFlow()

    /** A new lobby with [host] in it playing [decks], or null when it couldn't be created (no connection). */
    suspend fun create(host: Member, game: GameId, decks: List<DeckChoice>): LobbySession? = guarded(null) {
        repeat(CODE_ATTEMPTS) {
            val code = newCode()
            val id = withTimeoutOrNull(WRITE_TIMEOUT_MILLIS) { repo.createLobby(host, game, decks, code) } ?: return@repeat
            return@guarded open(id, code, host, isHost = true)
        }
        null
    }

    /** What a joiner sees before joining: the host's name and the game. */
    suspend fun peek(code: String): Peek = guarded(Peek.Failed) {
        val clean = RoomCode.normalize(code) ?: return@guarded Peek.NotFound
        lookUp(clean)
    }

    suspend fun join(code: String, me: Member): JoinResult = guarded(JoinResult.Failed) {
        val clean = RoomCode.normalize(code) ?: return@guarded JoinResult.NotFound
        val info = when (val found = lookUp(clean)) {
            is Peek.Found -> found.info
            Peek.NotFound -> return@guarded JoinResult.NotFound
            Peek.Failed -> return@guarded JoinResult.Failed
        }
        // Already in this lobby (the invite link tapped again): keep the seat instead of leaving and rejoining.
        _active.value?.takeIf { it.lobbyId == info.lobbyId && it.me.uid == me.uid }?.let { return@guarded JoinResult.Joined(it) }
        // A join that times out may still land on the server afterwards, so the seat is given back either way:
        // otherwise the lobby shows a member with nobody behind it.
        val joined = withTimeoutOrNull(WRITE_TIMEOUT_MILLIS) { repo.join(info.lobbyId, me) }
        if (joined == null) {
            undoJoin(info.lobbyId, me.uid)
            return@guarded JoinResult.Failed
        }
        if (!joined) return@guarded JoinResult.Refused
        val members = withTimeoutOrNull(WRITE_TIMEOUT_MILLIS) { repo.observe(info.lobbyId).first { it.meta != null }.members }
        if (members == null) {
            undoJoin(info.lobbyId, me.uid)
            return@guarded JoinResult.Failed
        }
        if (isFull(members, me.uid)) {
            repo.leave(info.lobbyId, me.uid)
            return@guarded JoinResult.Full
        }
        JoinResult.Joined(open(info.lobbyId, clean, me, isHost = false))
    }

    /** Takes the seat back after a join that never finished; a failure here is nothing the joiner can act on. */
    private suspend fun undoJoin(lobbyId: String, uid: String) {
        guarded(Unit) { withTimeoutOrNull(WRITE_TIMEOUT_MILLIS) { repo.leave(lobbyId, uid) } }
    }

    // A missing code and a database that doesn't answer are different messages for the joiner.
    private suspend fun lookUp(code: String): Peek =
        withTimeoutOrNull(WRITE_TIMEOUT_MILLIS) { repo.resolve(code)?.let { Peek.Found(it) } ?: Peek.NotFound } ?: Peek.Failed

    private suspend fun open(lobbyId: String, code: String, me: Member, isHost: Boolean): LobbySession {
        val offset = withTimeoutOrNull(WRITE_TIMEOUT_MILLIS) { repo.serverTimeOffset() } ?: 0L
        _active.value?.leave()
        return LobbySession(repo, library, entitlements, onNight, loadDeck, random, scope, clock, ticks, lobbyId, code, me, isHost, offset) { gone ->
            _active.compareAndSet(gone, null)
        }.also { _active.value = it }
    }

    private suspend fun <T> guarded(fallback: T, block: suspend () -> T): T =
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            fallback
        }
}

/**
 * This phone's seat in one lobby. On the host it also runs the game (spec §10.4): it applies its own and the members'
 * actions through [HostReferee], skips players who drop and publishes every new state. Members only send actions.
 */
class LobbySession internal constructor(
    private val repo: LobbyRepository,
    /** The host's playable cards when a game starts (they grow after a purchase). */
    private val library: () -> ContentLibrary,
    private val entitlements: () -> Entitlements,
    private val onNight: (NightCounts) -> Unit,
    private val loadDeck: suspend (String) -> CustomDeck?,
    private val random: Random,
    private val parent: CoroutineScope,
    private val clock: () -> Long,
    private val ticks: Flow<Unit>,
    val lobbyId: String,
    val code: String,
    val me: Member,
    val isHost: Boolean,
    private val serverOffset: Long,
    private val onGone: (LobbySession) -> Unit,
) {
    private val scope = CoroutineScope(parent.coroutineContext + SupervisorJob(parent.coroutineContext[Job]))
    private val lostAccess = MutableStateFlow(false)
    private val left = MutableStateFlow(false)
    private val mutex = Mutex()
    private var current: SessionState? = null

    /** The pool decks the running game was started with: it keeps them whatever happens to the pool. */
    private var gameDecks: List<CustomDeck> = emptyList()
    private val toPublish = MutableStateFlow<Pending?>(null)

    /** Spec §6.1: this member said "18+" for a Spicy lobby (on joining, or when the host switched to Spicy). */
    var adultConfirmed: Boolean = false

    val snapshot: StateFlow<LobbySnapshot?> =
        repo.observe(lobbyId).catch { lostAccess.value = true }.stateIn(scope, SharingStarted.Eagerly, null)

    val chat: StateFlow<List<ChatMessage>> =
        repo.chat(lobbyId).catch { }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    private val _pool = MutableStateFlow<List<PoolDeck>>(emptyList())

    /** The room's approved decks (spec 2026-12-23-custom-decks); one that can't be read is left out. */
    val pool: StateFlow<List<PoolDeck>> = _pool.asStateFlow()

    /** True once this phone has had no connection for [OFFLINE_BANNER_DELAY_MILLIS]; false again as soon as it's back. */
    val offline: StateFlow<Boolean> = repo.connected().catch { }.transformLatest { connected ->
        if (connected) {
            emit(false)
        } else {
            delay(OFFLINE_BANNER_DELAY_MILLIS)
            emit(true)
        }
    }.stateIn(scope, SharingStarted.Eagerly, false)

    private val _exit = MutableStateFlow<LobbyExit?>(null)

    /**
     * Set once this phone is out of the lobby; a removed member loses read access, which also counts as removed.
     *
     * It is a plain flow fed by the lobby's data rather than a [stateIn] of it, because leaving cancels [scope] and
     * the screen still has to be able to say why the lobby ended after that.
     */
    val exit: StateFlow<LobbyExit?> = _exit.asStateFlow()

    /**
     * Who counts as present right now ([isOnline]), this phone always among them. Everything that asks "is someone
     * there?" reads this one flow, so the referee and every screen agree, and all of them react within a heartbeat.
     */
    val present: StateFlow<Set<String>> = combine(snapshot, ticks.onStart { emit(Unit) }) { snap, _ ->
        snap?.members.orEmpty().filter { isOnline(it, now()) }.map { it.uid }.toSet() + me.uid
    }.stateIn(scope, SharingStarted.Eagerly, setOf(me.uid))

    init {
        scope.launch {
            combine(snapshot, lostAccess) { snap, lost ->
                when {
                    snap?.meta?.status == LobbyStatus.CLOSED -> LobbyExit.CLOSED
                    lost -> LobbyExit.REMOVED
                    snap?.meta != null && snap.members.none { it.uid == me.uid } -> LobbyExit.REMOVED
                    else -> null
                }
            // Once this phone has left, [leave] has already said why, and the lobby's data must not talk over it.
            }.collect { if (!left.value) _exit.value = it }
        }
        scope.launch {
            repo.pool(lobbyId).catch { }.collectLatest { entries ->
                if (isHost) dropRemoved(entries)
                _pool.value = load(entries)
            }
        }
        scope.launch { quietly { repo.stayOnline(lobbyId, me.uid, isHost) } }
        if (isHost) {
            scope.launch { toPublish.filterNotNull().collect { quietly { repo.publish(lobbyId, it.session) } } }
            scope.launch { applyMemberActions() }
            scope.launch { snapshot.filterNotNull().collect { mutex.withLock { current?.let { update(it) } } } }
            // A member going quiet changes nothing in the lobby's data, so the referee is nudged by [present] too.
            scope.launch { present.collect { mutex.withLock { current?.let { update(it) } } } }
            scope.launch { closeAfterLongOutage() }
        }
    }

    /** Server time, so every phone counts the host's reconnect window the same way. */
    fun now(): Long = clock() + serverOffset

    fun hostStatus(snap: LobbySnapshot): HostStatus {
        val meta = snap.meta ?: return HostStatus.Online
        return if (isHost) HostStatus.Online else hostStatus(meta.hostOnline, meta.hostSeenAt, now())
    }

    /** Host: starts [LobbyMeta.game] with the online members (Cup Pong: the two in [players]). False if it can't. */
    suspend fun startGame(players: List<String>? = null): Boolean {
        if (!isHost) return false
        val snap = snapshot.value ?: return false
        val meta = snap.meta ?: return false
        // A one-phone game can't be refereed; only a lobby written by another app version could name one.
        if (!meta.game.playsOnline) return false
        val ready = playerOrder(snap.members).filter { it.uid in present.value }
        val chosen = if (players != null) ready.filter { it.uid in players } else ready
        val enough = if (meta.game == GameId.CUP_PONG) chosen.size == 2 else chosen.size >= meta.game.minPlayers
        if (!enough) return false
        // Rights may have changed since the decks were chosen (spec 2026-12-23-deck-mix); the lobby shows what plays.
        // Pool decks are read again: one that was taken out or lost its approval doesn't play.
        val pooled = load(_pool.value.filter { it.deck.choice in meta.decks }.map { PoolEntry(it.deck.id, it.uid) }).map { it.deck }
        val open = pooled.map { it.choice }.toSet()
        val playable = meta.decks.filter { !it.isCustom || it in open }.ifEmpty { listOf(DeckChoice(meta.decks.displayLevel())) }
        val decks = entitlements().cleanDecks(playable, open)
        mutex.withLock {
            gameDecks = pooled
            val next = HostReferee.start(meta.game, decks, chosen, gameLibrary(), random, seq = (current?.seq ?: 0) + 1, hostUid = me.uid)
            if (!write { repo.setMeta(lobbyId, meta.game, decks, LobbyStatus.PLAYING) }) return false
            update(next)
        }
        return true
    }

    /** Host: everyone goes back to the lobby. */
    suspend fun endGame() {
        if (!isHost) return
        val meta = snapshot.value?.meta ?: return
        mutex.withLock {
            current = null
            toPublish.value = Pending(null)
            write { repo.setMeta(lobbyId, meta.game, meta.decks, LobbyStatus.LOBBY) }
        }
    }

    /** Host, between games: picks the next game and the decks it plays. */
    suspend fun setGame(game: GameId, decks: List<DeckChoice>) {
        if (!isHost || current != null || decks.isEmpty()) return
        write { repo.setMeta(lobbyId, game, decks, LobbyStatus.LOBBY) }
    }

    suspend fun send(action: OnlineAction) {
        if (isHost) {
            mutex.withLock { current?.let { s -> HostReferee.apply(s, me.uid, action, random)?.let { played(s, it) } } }
        } else {
            write { repo.sendAction(lobbyId, me.uid, encodeAction(action)) }
        }
    }

    /** Host: takes a hidden card out of the running game (spec 2026-12-23-hide-card). */
    suspend fun hideCard(cardId: String) {
        if (!isHost) return
        mutex.withLock { current?.let { s -> HostReferee.hideCard(s, cardId, random)?.let { update(it) } } }
    }

    /** Puts one of this user's approved decks into the room's pool. */
    suspend fun addDeck(deckId: String) {
        write { repo.addToPool(lobbyId, PoolEntry(deckId, me.uid)) }
    }

    /** The host takes out any deck, a member their own. */
    suspend fun removeDeck(entry: PoolDeck) {
        if (isHost || entry.uid == me.uid) write { repo.removeFromPool(lobbyId, entry.deck.id) }
    }

    /** A chosen deck that left the pool is no longer chosen; with nothing left, the level's base deck is. */
    private suspend fun dropRemoved(entries: List<PoolEntry>) {
        val meta = snapshot.value?.meta ?: return
        val pooled = entries.map { CustomDeck.THEME_PREFIX + it.deckId }.toSet()
        val left = meta.decks.filter { !it.isCustom || it.theme in pooled }
        if (left.size < meta.decks.size) setGame(meta.game, left.ifEmpty { listOf(DeckChoice(meta.decks.displayLevel())) })
    }

    private fun gameLibrary(): ContentLibrary = library().withDecks(gameDecks)

    private suspend fun load(entries: List<PoolEntry>): List<PoolDeck> = coroutineScope {
        entries.map { entry ->
            async { quietly { withTimeoutOrNull(WRITE_TIMEOUT_MILLIS) { loadDeck(entry.deckId) } }?.let { PoolDeck(it, entry.uid) } }
        }.awaitAll().filterNotNull()
    }

    suspend fun removePlayer(uid: String) {
        if (isHost && uid != me.uid) write { repo.remove(lobbyId, uid) }
    }

    suspend fun sendChat(text: String) {
        val clean = text.trim().take(CHAT_MAX_LENGTH).trim()
        if (clean.isNotEmpty()) write { repo.sendChat(lobbyId, me.uid, me.name, clean) }
    }

    /**
     * Leaves the lobby (the host closes it). Runs on the app's scope, so it finishes after the screen is gone, and it
     * waits for a connection if there is none: a close that quietly failed would leave the lobby open for everyone.
     */
    fun leave(afterOutage: Boolean = false) {
        if (left.value) return
        _exit.value = if (afterOutage) LobbyExit.TIMED_OUT else LobbyExit.LEFT
        left.value = true
        onGone(this)
        parent.launch {
            if (!write { closeOrLeave() }) {
                quietly {
                    withTimeoutOrNull(CLOSE_WAIT_MILLIS) {
                        repo.connected().first { it }
                        write { closeOrLeave() }
                    }
                }
            }
            // Last, not first: [exit] lives on this scope, and the screen still has to say why the lobby ended.
            scope.cancel()
        }
    }

    private suspend fun closeOrLeave() = if (isHost) repo.close(lobbyId) else repo.leave(lobbyId, me.uid)

    /** A player's action took the game from [before] to [next]. Call with [mutex] held. */
    private fun played(before: SessionState, next: SessionState) {
        onNight(nightCounts(before, next))
        update(next)
    }

    /** Applies [next], skips players who are offline, and queues it for publishing. Call with [mutex] held. */
    private fun update(next: SessionState) {
        val settled = HostReferee.skipOffline(next, present.value, random) ?: next
        if (settled == current) return
        current = settled
        // A skipped turn is nobody's doing, but a vote opened because the rest are offline still picks someone.
        next.mostLikely?.let { ml -> settled.mostLikely?.let { onNight(nightCounts(ml, it)) } }
        toPublish.value = Pending(HostReferee.withCardTexts(settled, gameLibrary()))
    }

    private suspend fun applyMemberActions() {
        val handled = mutableSetOf<String>()
        repo.actions(lobbyId).catch { }.collect { records ->
            handled.retainAll(records.map { it.key }.toSet())
            for (record in records) {
                if (!handled.add(record.key)) continue
                val action = try {
                    decodeAction(record.json)
                } catch (e: Exception) {
                    null
                }
                if (action != null) {
                    mutex.withLock { current?.let { s -> HostReferee.apply(s, record.uid, action, random)?.let { played(s, it) } } }
                }
                scope.launch { write { repo.deleteAction(lobbyId, record.key) } }
            }
        }
    }

    /** Spec §5.2: a host away for [HOST_TIMEOUT_MILLIS] finds the lobby closed; members already left by then. */
    private suspend fun closeAfterLongOutage() {
        var lostAt: Long? = null
        repo.connected().catch { }.collect { connected ->
            if (!connected) {
                if (lostAt == null) lostAt = clock()
            } else {
                val since = lostAt
                lostAt = null
                if (since != null && clock() - since >= HOST_TIMEOUT_MILLIS) leave(afterOutage = true)
            }
        }
    }

    private suspend fun write(block: suspend () -> Unit): Boolean = quietly { withTimeoutOrNull(WRITE_TIMEOUT_MILLIS) { block() } != null } ?: false

    private suspend fun <T> quietly(block: suspend () -> T): T? =
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }

    // Identity, not equality: publishing the same state twice must still go out.
    private class Pending(val session: SessionState?)
}
