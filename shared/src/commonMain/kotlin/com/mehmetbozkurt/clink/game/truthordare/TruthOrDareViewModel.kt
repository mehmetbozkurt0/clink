package com.mehmetbozkurt.clink.game.truthordare

import androidx.lifecycle.ViewModel
import com.mehmetbozkurt.clink.content.ContentLibrary
import com.mehmetbozkurt.clink.content.DeckChoice
import com.mehmetbozkurt.clink.core.mvi.Store
import kotlinx.coroutines.flow.StateFlow
import kotlin.random.Random

/** Keeps the session alive across configuration changes (e.g. a language switch). */
class TruthOrDareViewModel(
    players: List<String>,
    decks: List<DeckChoice>,
    /** The cards as the game started: its card ids keep their text even if the rights or own decks change meanwhile. */
    val library: ContentLibrary,
    random: Random,
) : ViewModel() {
    private val store = Store(initialTruthOrDareState(players, decks, library), TruthOrDareReducer, random)

    val state: StateFlow<TruthOrDareState> = store.state

    fun onAction(action: TodAction) = store.dispatch(action)
}
