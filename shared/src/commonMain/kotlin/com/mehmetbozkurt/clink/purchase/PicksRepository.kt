package com.mehmetbozkurt.clink.purchase

import kotlinx.coroutines.flow.StateFlow

/** The themes the signed-in user picked with Clink+ (`plusPicks/{uid}`); empty when signed out or a guest. */
interface PicksRepository {
    val picks: StateFlow<List<String>>

    /** Throws when the rules refuse it (no Clink+, no picks left, theme already owned) or the server can't be reached. */
    suspend fun add(themeId: String)

    /** Removes picks whose theme the user bought since, so the pick can be used again. */
    suspend fun clearFreed(freed: List<String>)
}
