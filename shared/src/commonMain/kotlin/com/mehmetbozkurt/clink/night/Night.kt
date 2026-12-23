package com.mehmetbozkurt.clink.night

import com.mehmetbozkurt.clink.content.CardType
import com.mehmetbozkurt.clink.game.cuppong.CpPhase
import com.mehmetbozkurt.clink.game.cuppong.CupPongState
import com.mehmetbozkurt.clink.game.mostlikely.MostLikelyState
import com.mehmetbozkurt.clink.game.spinthebottle.SpinNotice
import com.mehmetbozkurt.clink.game.spinthebottle.SpinPhase
import com.mehmetbozkurt.clink.game.spinthebottle.SpinState
import com.mehmetbozkurt.clink.game.truthordare.TodNotice
import com.mehmetbozkurt.clink.game.truthordare.TodPhase
import com.mehmetbozkurt.clink.game.truthordare.TruthOrDareState
import com.mehmetbozkurt.clink.online.SessionState
import kotlinx.serialization.Serializable

/** A new night starts once nothing has been counted for this long. */
const val NIGHT_GAP_MILLIS = 8 * 60 * 60 * 1000L

/** What the night counts per player; the summary's titles come in this order. */
@Serializable
enum class NightStat { DARE, PASS, TRUTH, PICKED, PONG_WIN }

/** How often each player, by name, did each thing. */
typealias NightCounts = Map<NightStat, Map<String, Int>>

/** One line of the summary: the player or players (a tie) with the most of [stat]. */
data class NightTitle(val stat: NightStat, val names: List<String>, val count: Int)

/** The running night on this phone (spec 2026-12-23-night-summary): names and counts only, never a question or answer. */
@Serializable
data class Night(val lastPlayedAt: Long = 0, val counts: NightCounts = emptyMap()) {

    private fun isOver(now: Long) = now - lastPlayedAt >= NIGHT_GAP_MILLIS

    /** The night with [more] added at [now]; the counts start over when the last night has ended. */
    fun plus(more: NightCounts, now: Long): Night {
        val base = if (isOver(now)) emptyMap() else counts
        val merged = (base.keys + more.keys).associateWith { stat ->
            val old = base[stat].orEmpty()
            val new = more[stat].orEmpty()
            // A pick taken back ("wrong person") comes in as -1.
            (old.keys + new.keys).associateWith { (old[it] ?: 0) + (new[it] ?: 0) }.filterValues { it > 0 }
        }
        return Night(lastPlayedAt = now, counts = merged.filterValues { it.isNotEmpty() })
    }

    /** The titles to show at [now]; none once the night has ended. */
    fun titles(now: Long): List<NightTitle> {
        if (isOver(now)) return emptyList()
        return NightStat.entries.mapNotNull { stat ->
            val players = counts[stat].orEmpty()
            val most = players.values.maxOrNull() ?: return@mapNotNull null
            NightTitle(stat, players.filterValues { it == most }.keys.toList(), most)
        }
    }
}

/** What one step of Truth or Dare adds: the card on screen was done, or refused for a penalty. */
fun nightCounts(before: TruthOrDareState, after: TruthOrDareState): NightCounts {
    val card = before.phase as? TodPhase.ShowingCard ?: return emptyMap()
    val stat = when {
        // Refusing with no penalty cards goes straight to the next turn, with a notice.
        after.phase is TodPhase.ShowingPenalty || after.notice == TodNotice.NO_PENALTY_CARDS -> NightStat.PASS
        after.phase == TodPhase.Choosing -> if (card.type == CardType.DARE) NightStat.DARE else NightStat.TRUTH
        else -> return emptyMap()
    }
    return mapOf(stat to mapOf(before.players[before.currentPlayer] to 1))
}

/** What one step of Spin the Bottle adds: the answerer took the penalty instead. */
fun nightCounts(before: SpinState, after: SpinState): NightCounts {
    val asking = before.phase as? SpinPhase.Asking ?: return emptyMap()
    val refused = after.phase is SpinPhase.ShowingPenalty || after.notice == SpinNotice.NO_PENALTY_CARDS
    return if (refused) mapOf(NightStat.PASS to mapOf(before.players[asking.answerer] to 1)) else emptyMap()
}

/** What one step of Most Likely To adds: who was picked, or -1 for a pick taken back. */
fun nightCounts(before: MostLikelyState, after: MostLikelyState): NightCounts {
    val picked = after.players.indices
        .map { after.players[it] to after.picks[it] - before.picks[it] }
        .filter { it.second != 0 }
    return if (picked.isEmpty()) emptyMap() else mapOf(NightStat.PICKED to picked.toMap())
}

/** What one step of Cup Pong adds: the winner, once the match ends. */
fun nightCounts(before: CupPongState, after: CupPongState): NightCounts {
    val over = after.phase as? CpPhase.MatchOver ?: return emptyMap()
    return if (before.phase == CpPhase.Aiming) mapOf(NightStat.PONG_WIN to mapOf(after.players[over.winner] to 1)) else emptyMap()
}

/** What one step of an online game adds; a session only ever holds one game. */
fun nightCounts(before: SessionState, after: SessionState): NightCounts {
    before.tod?.let { b -> after.tod?.let { return nightCounts(b, it) } }
    before.spin?.let { b -> after.spin?.let { return nightCounts(b, it) } }
    before.mostLikely?.let { b -> after.mostLikely?.let { return nightCounts(b, it) } }
    before.cupPong?.let { b -> after.cupPong?.let { return nightCounts(b, it) } }
    return emptyMap()
}
