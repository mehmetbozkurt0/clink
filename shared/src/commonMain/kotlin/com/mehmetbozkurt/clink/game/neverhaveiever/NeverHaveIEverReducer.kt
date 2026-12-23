package com.mehmetbozkurt.clink.game.neverhaveiever

import com.mehmetbozkurt.clink.core.mvi.Reducer
import kotlin.random.Random

/** Next → the next card from the deck (it reshuffles when empty). A level without cards stays as it is. */
object NeverHaveIEverReducer : Reducer<NeverHaveIEverState, NeverAction> {

    override fun reduce(state: NeverHaveIEverState, action: NeverAction, random: Random): NeverHaveIEverState =
        when (action) {
            NeverAction.Next -> next(state, random)
            is NeverAction.Hide -> {
                val rest = state.copy(deck = state.deck.without(action.cardId))
                if (state.cardId == action.cardId) next(rest, random) else rest
            }
        }

    private fun next(state: NeverHaveIEverState, random: Random): NeverHaveIEverState {
        val (cardId, rest) = state.deck.draw(random) ?: return state
        return state.copy(deck = rest, cardId = cardId)
    }
}
