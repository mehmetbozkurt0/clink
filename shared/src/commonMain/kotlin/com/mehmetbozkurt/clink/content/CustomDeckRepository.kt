package com.mehmetbozkurt.clink.content

import kotlinx.coroutines.flow.StateFlow

/** The signed-in user's own decks (spec 2026-12-23-custom-decks). Refused writes fail with an exception. */
interface CustomDeckRepository {
    /** By name; empty while signed out or not loaded yet. */
    val decks: StateFlow<List<CustomDeck>>

    /** Adds [deck], or replaces the one with its id. */
    suspend fun save(deck: CustomDeck)

    suspend fun delete(id: String)

    /** Anyone's deck with this id if it is approved for online play, read from the server; null otherwise. */
    suspend fun approved(id: String): CustomDeck?

    /** Deletes every deck and card report of [uid] on the server (account deletion). */
    suspend fun deleteAll(uid: String)
}
