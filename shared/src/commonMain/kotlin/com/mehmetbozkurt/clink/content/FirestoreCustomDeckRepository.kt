package com.mehmetbozkurt.clink.content

import com.mehmetbozkurt.clink.account.AuthUser
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.firestore.DocumentSnapshot
import dev.gitlive.firebase.firestore.FirebaseFirestore
import dev.gitlive.firebase.firestore.firestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable

/** `customDecks/{id}`. */
@Serializable
internal class DeckDocument(
    val owner: String,
    val name: String,
    val level: Level,
    val cards: List<CustomCard>,
    val status: DeckStatus,
)

/** The deck in this document, or null when it doesn't exist or this app version can't read it. */
internal fun DocumentSnapshot.toDeck(): CustomDeck? =
    if (!exists) null else runCatching { data<DeckDocument>() }.getOrNull()?.let { CustomDeck(id, it.name, it.level, it.cards, it.status) }

/** How long a write waits for the server's answer. Offline it is already in the local cache and is sent later. */
private const val ANSWER_WAIT_MILLIS = 3_000L

/** [CustomDeckRepository] on `customDecks/{id}`, following the signed-in [user]. */
@OptIn(ExperimentalCoroutinesApi::class)
class FirestoreCustomDeckRepository(
    private val user: StateFlow<AuthUser?>,
    scope: CoroutineScope,
    private val db: FirebaseFirestore = Firebase.firestore,
) : CustomDeckRepository {

    private val collection get() = db.collection("customDecks")

    private fun ownedBy(uid: String) = collection.where { "owner" equalTo uid }

    override val decks: StateFlow<List<CustomDeck>> = user
        .flatMapLatest { u ->
            if (u == null || u.isAnonymous) {
                flowOf(emptyList())
            } else {
                ownedBy(u.uid).snapshots
                    .map { snapshot ->
                        // A deck this app version can't read is left out instead of taking the others with it.
                        snapshot.documents.mapNotNull { it.toDeck() }.sortedBy { it.name.lowercase() }
                    }
                    .catch { emit(emptyList()) }
            }
        }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    override suspend fun save(deck: CustomDeck) {
        val uid = user.value?.uid ?: error("Not signed in")
        withTimeoutOrNull(ANSWER_WAIT_MILLIS) {
            collection.document(deck.id).set(DeckDocument(uid, deck.name, deck.level, deck.cards, deck.status))
        }
    }

    override suspend fun delete(id: String) {
        withTimeoutOrNull(ANSWER_WAIT_MILLIS) { collection.document(id).delete() }
    }

    // The rules refuse to read someone else's deck that isn't approved; the owner's own is checked here.
    override suspend fun approved(id: String): CustomDeck? =
        collection.document(id).get().toDeck()?.takeIf { it.status == DeckStatus.APPROVED }

    override suspend fun deleteAll(uid: String) {
        val reports = listOf("deckReports", "playerReports").flatMap { db.collection(it).where { "reporter" equalTo uid }.get().documents }
        (ownedBy(uid).get().documents + reports).forEach { it.reference.delete() }
    }
}
