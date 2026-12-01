package com.mehmetbozkurt.clink.game

import com.mehmetbozkurt.clink.content.CardType
import com.mehmetbozkurt.clink.content.Theme

/** The card types a game draws from (spec 2026-12-01-clink-plus): a theme must cover all of them to show up. */
fun GameId.needs(): Set<CardType> = when (this) {
    GameId.TRUTH_OR_DARE -> setOf(CardType.TRUTH, CardType.DARE, CardType.PENALTY)
    GameId.SPIN_THE_BOTTLE, GameId.CUP_PONG -> setOf(CardType.PENALTY)
    GameId.MOST_LIKELY_TO -> setOf(CardType.MOST_LIKELY, CardType.PENALTY)
    GameId.NEVER_HAVE_I_EVER -> setOf(CardType.NEVER_HAVE_I_EVER)
}

/** The decks every turn draws from; when one of them runs out in the Spicy preview, Clink+ is offered. */
fun GameId.mainTypes(): Set<CardType> = when (this) {
    GameId.TRUTH_OR_DARE -> setOf(CardType.TRUTH, CardType.DARE)
    GameId.SPIN_THE_BOTTLE, GameId.CUP_PONG -> setOf(CardType.PENALTY)
    GameId.MOST_LIKELY_TO -> setOf(CardType.MOST_LIKELY)
    GameId.NEVER_HAVE_I_EVER -> setOf(CardType.NEVER_HAVE_I_EVER)
}

fun Theme.availableIn(game: GameId): Boolean = types.containsAll(game.needs())
