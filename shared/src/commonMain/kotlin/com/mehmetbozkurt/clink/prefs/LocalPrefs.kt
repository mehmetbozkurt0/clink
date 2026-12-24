package com.mehmetbozkurt.clink.prefs

import com.mehmetbozkurt.clink.night.Night
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.json.Json

/** Where the local preferences are stored on the phone, as text (the platform only reads and writes a file). */
interface LocalStore {
    suspend fun read(): String?
    suspend fun write(text: String)
}

/**
 * Things the app remembers on this phone only: which tours were seen, haptics on/off, the hidden cards and
 * tonight's counts.
 *
 * The guest's name and avatar live here too, but only while the app is running: they are [Transient], so they are
 * never written to the file and never read back from it. A guest identity lasts one session and is gone on restart.
 */
@Serializable
data class LocalPrefs(
    val joinTourSeen: Boolean = false,
    val playTourSeen: Boolean = false,
    @Transient val guestName: String? = null,
    @Transient val guestAvatar: String? = null,
    val hapticsOn: Boolean = true,
    /** Theme ids the store has shown; a theme not in here lights the home store dot (spec 2026-12-10-store-clarity). */
    val storeSeenThemes: Set<String> = emptySet(),
    /** Ids of the cards the player hid (spec 2026-12-23-hide-card); kept, but unused, while Clink+ is off. */
    val hiddenCards: Set<String> = emptySet(),
    /** Tonight's counts for the night summary (spec 2026-12-23-night-summary). */
    val night: Night = Night(),
    /** The rules for what users write were accepted (spec 2026-12-24-ugc-safety). */
    val termsAccepted: Boolean = false,
    /** Uids of the players whose chat messages stay hidden on this phone. */
    val blockedPlayers: Set<String> = emptySet(),
)

/** Holds [LocalPrefs] in memory for the UI and saves every change; a missing or broken file simply means defaults. */
class PrefsRepository(private val store: LocalStore) {
    private val _prefs = MutableStateFlow(LocalPrefs())
    private val writing = Mutex()
    val prefs: StateFlow<LocalPrefs> = _prefs.asStateFlow()

    suspend fun load() {
        _prefs.value = try {
            store.read()?.let { json.decodeFromString(LocalPrefs.serializer(), it) } ?: LocalPrefs()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            LocalPrefs()
        }
    }

    suspend fun update(change: (LocalPrefs) -> LocalPrefs) {
        _prefs.value = change(_prefs.value)
        try {
            // One write at a time, always of the newest prefs, so a slow older write can't land last.
            writing.withLock { store.write(json.encodeToString(LocalPrefs.serializer(), _prefs.value)) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Not saved: the choice still holds for this session, and the next change tries again.
        }
    }

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
    }
}
