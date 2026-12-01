package com.mehmetbozkurt.clink.ui.online

import com.mehmetbozkurt.clink.content.Level
import com.mehmetbozkurt.clink.game.GameId
import com.mehmetbozkurt.clink.online.LobbyMeta
import com.mehmetbozkurt.clink.online.LobbyStatus
import com.mehmetbozkurt.clink.online.SessionState
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class IsPlayingTest {
    private fun meta(status: LobbyStatus) =
        LobbyMeta("h", "ABC234", GameId.TRUTH_OR_DARE, Level.CASUAL, status, hostOnline = true, hostSeenAt = null)

    private fun session(game: GameId) = SessionState(1, game, Level.CASUAL, listOf("h", "g"))

    @Test
    fun aRunningOnlineGameIsPlaying() =
        assertTrue(isPlaying(meta(LobbyStatus.PLAYING), session(GameId.TRUTH_OR_DARE)))

    @Test
    fun aOnePhoneGameIsNeverPlaying() =
        assertFalse(isPlaying(meta(LobbyStatus.PLAYING), session(GameId.NEVER_HAVE_I_EVER)))

    @Test
    fun aLobbyIsNotPlaying() =
        assertFalse(isPlaying(meta(LobbyStatus.LOBBY), session(GameId.TRUTH_OR_DARE)))

    @Test
    fun aMissingSessionOrMetaIsNotPlaying() {
        assertFalse(isPlaying(meta(LobbyStatus.PLAYING), null))
        assertFalse(isPlaying(null, session(GameId.TRUTH_OR_DARE)))
    }
}
