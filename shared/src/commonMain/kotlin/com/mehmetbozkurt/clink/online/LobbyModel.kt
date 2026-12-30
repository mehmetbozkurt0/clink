package com.mehmetbozkurt.clink.online

import com.mehmetbozkurt.clink.content.CustomDeck
import com.mehmetbozkurt.clink.content.DeckChoice
import com.mehmetbozkurt.clink.content.Level
import com.mehmetbozkurt.clink.game.GameId
import com.mehmetbozkurt.clink.game.PlayerNames
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Someone in a lobby. [uid] is the key of `members/{uid}`.
 *
 * [online] is the presence flag: their phone sets it, and the server clears it with `onDisconnect` when the connection
 * ends. That is reliable but slow — a phone that dies without saying goodbye stays `true` until the server's own
 * timeout runs out, about 100 s. [seenAt] is the heartbeat the phone refreshes every [MEMBER_HEARTBEAT_MILLIS], so a
 * phone that went quiet can be noticed within [MEMBER_TIMEOUT_MILLIS]. Use [isOnline], never either field alone.
 */
data class Member(
    val uid: String,
    val name: String,
    val avatarId: String,
    val joinedAt: Long,
    val online: Boolean = true,
    val seenAt: Long? = null,
)

@Serializable
enum class LobbyStatus {
    @SerialName("lobby") LOBBY,
    @SerialName("playing") PLAYING,
    @SerialName("closed") CLOSED,
}

/**
 * `lobbies/{id}/meta`: written by the host only. [decks] are the decks played (spec 2026-12-23-deck-mix). [level] (their
 * strongest) and [theme] (set only for a single theme deck) are kept for app versions that don't read [decks]; a lobby
 * written by such a version has no decks, so they default to its level and theme.
 */
data class LobbyMeta(
    val hostUid: String,
    val code: String,
    val game: GameId,
    val level: Level,
    val status: LobbyStatus,
    val hostOnline: Boolean,
    val hostSeenAt: Long?,
    val theme: String? = null,
    val decks: List<DeckChoice> = listOf(DeckChoice(level, theme)),
)

/** The theme old app versions see: only a single theme deck has one. */
val List<DeckChoice>.singleTheme: String? get() = singleOrNull()?.theme

/** `codes/{code}`: what a joiner sees before joining (the lobby itself is readable only by members). */
data class CodeInfo(val lobbyId: String, val game: GameId, val level: Level, val hostName: String, val theme: String? = null)

/** `lobbies/{id}/pool/{deckId}`: [uid] added this deck to the room. The deck itself is read from Firestore. */
data class PoolEntry(val deckId: String, val uid: String)

/** An approved deck in the room's pool (spec 2026-12-23-custom-decks), added by [uid]. */
data class PoolDeck(val deck: CustomDeck, val uid: String)

/** More decks than this in a room are ignored. */
const val POOL_MAX = 20

data class ChatMessage(val id: String, val uid: String, val name: String, val text: String, val at: Long)

const val CHAT_MAX_LENGTH = 300
const val HOST_TIMEOUT_MILLIS = 60_000L

/** How often a phone refreshes its own `members/{uid}/seenAt`. */
const val MEMBER_HEARTBEAT_MILLIS = 5_000L

/** A member whose heartbeat is older than this counts as gone. Three missed beats, so one lost write is forgiven. */
const val MEMBER_TIMEOUT_MILLIS = 15_000L

/**
 * Whether [member] counts as present at [now] (server time). The presence flag has to say so, and the heartbeat must
 * not be stale. A member with no heartbeat at all has only just joined or is on an older build, so presence decides
 * alone — that is the slow path this heartbeat exists to shorten, never a reason to drop someone.
 */
fun isOnline(member: Member, now: Long): Boolean {
    if (!member.online) return false
    val seenAt = member.seenAt ?: return true
    return now - seenAt < MEMBER_TIMEOUT_MILLIS
}

/**
 * A yes or no read from the database, or null when it is neither. Android writes true and false, but the library sends
 * an iPhone's as 1 and 0; read as anything else, every iPhone would look offline and lose its turns.
 */
fun flagOf(value: Any?): Boolean? = when (value) {
    is Boolean -> value
    is Number -> value.toLong() != 0L
    else -> null
}

sealed interface HostStatus {
    data object Online : HostStatus
    data class Reconnecting(val secondsLeft: Int) : HostStatus
    data object Gone : HostStatus
}

/**
 * Spec §5.2: when the host drops, the others see "host reconnecting"; after 60 s the lobby closes. A host that is
 * offline without a known time (it never reached the server) counts from [now].
 */
fun hostStatus(hostOnline: Boolean, hostSeenAt: Long?, now: Long): HostStatus {
    if (hostOnline) return HostStatus.Online
    val elapsed = (now - (hostSeenAt ?: now)).coerceAtLeast(0)
    if (elapsed >= HOST_TIMEOUT_MILLIS) return HostStatus.Gone
    return HostStatus.Reconnecting(((HOST_TIMEOUT_MILLIS - elapsed + 999) / 1000).toInt())
}

/** Who plays, in seat order: by join time (uid breaks ties), at most [PlayerNames.MAX]. */
fun playerOrder(members: List<Member>): List<Member> =
    members.sortedWith(compareBy({ it.joinedAt }, { it.uid })).take(PlayerNames.MAX)

/** A member who joined after the lobby already had [PlayerNames.MAX] players. */
fun isFull(members: List<Member>, uid: String): Boolean =
    members.any { it.uid == uid } && playerOrder(members).none { it.uid == uid }
