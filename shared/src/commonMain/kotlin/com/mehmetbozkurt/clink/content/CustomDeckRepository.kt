package com.mehmetbozkurt.clink.content

import kotlinx.coroutines.flow.StateFlow

/** The signed-in user's own decks (spec 2026-12-23-custom-decks). Refused writes fail with an exception. */
interface CustomDeckRepository {
    /** By name; empty while signed out or not loaded yet. */
    val decks: StateFlow<List<CustomDeck>>

    /** Adds [deck], or replaces the one with its id. */
    suspend fun save(deck: CustomDeck)

    suspend fun delete(id: String)

    /** Deletes every deck of [uid] on the server (account deletion). */
    suspend fun deleteAll(uid: String)
}
