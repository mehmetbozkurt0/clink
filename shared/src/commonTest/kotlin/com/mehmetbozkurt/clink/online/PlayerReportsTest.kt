package com.mehmetbozkurt.clink.online

import kotlin.test.Test
import kotlin.test.assertEquals

class PlayerReportsTest {
    private fun message(id: String, uid: String) = ChatMessage(id, uid, name = uid, text = "hi", at = 1)
    private val chat = listOf(message("1", "a"), message("2", "b"), message("3", "a"))

    @Test
    fun nobodyBlockedShowsEveryMessage() = assertEquals(chat, chat.without(emptySet()))

    @Test
    fun aBlockedPlayersMessagesAreHidden() = assertEquals(listOf("2"), chat.without(setOf("a")).map { it.id })
}
