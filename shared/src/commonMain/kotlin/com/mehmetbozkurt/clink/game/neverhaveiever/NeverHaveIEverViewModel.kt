package com.mehmetbozkurt.clink.game.neverhaveiever

import androidx.lifecycle.ViewModel
import com.mehmetbozkurt.clink.content.ContentLibrary
import com.mehmetbozkurt.clink.content.Level
import com.mehmetbozkurt.clink.core.mvi.Store
import kotlinx.coroutines.flow.StateFlow
import kotlin.random.Random

/** Keeps the session alive across configuration changes (e.g. a language switch). */
class NeverHaveIEverViewModel(
    level: Level,
    library: ContentLibrary,
    random: Random,
    theme: String? = null,
) : ViewModel() {
    private val store = Store(initialNeverHaveIEverState(level, library, random, theme), NeverHaveIEverReducer, random)

    val state: StateFlow<NeverHaveIEverState> = store.state

    fun onAction(action: NeverAction) = store.dispatch(action)
}
