package com.mehmetbozkurt.clink.prefs

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PrefsRepositoryTest {
    private class FakeStore(var text: String? = null) : LocalStore {
        override suspend fun read(): String? = text
        override suspend fun write(text: String) {
            this.text = text
        }
    }

    @Test
    fun emptyStoreGivesDefaults() = runTest {
        val repository = PrefsRepository(FakeStore())
        repository.load()
        assertEquals(LocalPrefs(), repository.prefs.value)
    }

    @Test
    fun corruptFileGivesDefaults() = runTest {
        val repository = PrefsRepository(FakeStore("{not json"))
        repository.load()
        assertEquals(LocalPrefs(), repository.prefs.value)
    }

    @Test
    fun oldFileWithoutHapticsKeepsThemOn() = runTest {
        val repository = PrefsRepository(FakeStore("""{"joinTourSeen":true}"""))
        repository.load()
        assertTrue(repository.prefs.value.hapticsOn)
    }

    @Test
    fun updateIsSavedAndReloaded() = runTest {
        val store = FakeStore()
        PrefsRepository(store).update { it.copy(joinTourSeen = true) }

        val reloaded = PrefsRepository(store)
        reloaded.load()
        assertTrue(reloaded.prefs.value.joinTourSeen)
    }

    @Test
    fun aGuestIdentityLastsOnlyThisSession() = runTest {
        val store = FakeStore()
        val repository = PrefsRepository(store)
        repository.update { it.copy(guestName = "Ayşe", guestAvatar = "robot") }
        assertEquals("Ayşe", repository.prefs.value.guestName)
        assertFalse(store.text.orEmpty().contains("Ayşe"))

        val restarted = PrefsRepository(store)
        restarted.load()
        assertNull(restarted.prefs.value.guestName)
        assertNull(restarted.prefs.value.guestAvatar)
    }

    @Test
    fun aGuestIdentityLeftInAnOldFileIsIgnored() = runTest {
        val repository = PrefsRepository(FakeStore("""{"guestName":"Ayşe","guestAvatar":"robot"}"""))
        repository.load()
        assertNull(repository.prefs.value.guestName)
        assertNull(repository.prefs.value.guestAvatar)
    }

    @Test
    fun anOldFileHasNoAcceptedTermsAndNoBlockedPlayers() = runTest {
        val repository = PrefsRepository(FakeStore("""{"joinTourSeen":true}"""))
        repository.load()
        assertFalse(repository.prefs.value.termsAccepted)
        assertEquals(emptySet(), repository.prefs.value.blockedPlayers)
    }

    @Test
    fun acceptedTermsAndBlockedPlayersAreReloaded() = runTest {
        val store = FakeStore()
        PrefsRepository(store).update { it.copy(termsAccepted = true, blockedPlayers = setOf("a")) }

        val reloaded = PrefsRepository(store)
        reloaded.load()
        assertTrue(reloaded.prefs.value.termsAccepted)
        assertEquals(setOf("a"), reloaded.prefs.value.blockedPlayers)
    }

    @Test
    fun unknownFieldsAreIgnored() = runTest {
        val repository = PrefsRepository(FakeStore("""{"playTourSeen":true,"later":1}"""))
        repository.load()
        assertTrue(repository.prefs.value.playTourSeen)
    }
}
