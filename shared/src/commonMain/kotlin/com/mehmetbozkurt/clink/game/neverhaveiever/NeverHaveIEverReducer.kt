package com.mehmetbozkurt.clink.game.neverhaveiever

import com.mehmetbozkurt.clink.core.mvi.Reducer
import kotlin.random.Random

/** Next → the next card from the deck (it reshuffles when empty). A level without cards stays as it is. */
object NeverHaveIEverReducer : Reducer<NeverHaveIEverState, NeverAction> {

    override fun reduce(state: NeverHaveIEverState, action: NeverAction, random: Random): NeverHaveIEverState =
        when (action) {
            NeverAction.Next -> {
                val (cardId, rest) = state.deck.draw(random) ?: return state
                state.copy(deck = rest, cardId = cardId)
            }
        }
}
