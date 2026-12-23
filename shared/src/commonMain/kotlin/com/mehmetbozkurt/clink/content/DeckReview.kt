package com.mehmetbozkurt.clink.content

import com.mehmetbozkurt.clink.account.AuthUser
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.firestore.FirebaseFirestore
import dev.gitlive.firebase.firestore.firestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.Serializable

/** A deck an admin has to look at: sent for online play, or with [reported] cards (ids). */
data class ReviewItem(val deck: CustomDeck, val reported: Set<String>)

/** Approving and reporting decks for online play (spec 2026-12-23-custom-decks, stage 2). */
interface DeckReview {
    /** Whether the signed-in user is one of the admins (`admins/{uid}`, added by hand in the console). */
    val isAdmin: StateFlow<Boolean>

    /** The decks waiting for a decision, reported ones first; always empty for anyone but an admin. */
    val queue: StateFlow<List<ReviewItem>>

    /** Admin: decides on [item]'s deck. Fails when the deck changed since it was read, so nothing unread is approved. */
    suspend fun decide(item: ReviewItem, approve: Boolean)

    /** Anyone signed in, guests too: reports [cardId] of an online deck. */
    suspend fun report(deckId: String, cardId: String)
}

/** The queue from the decks [pending] approval and the reported cards by deck, whose decks are in [reportedDecks]. */
fun reviewQueue(pending: List<CustomDeck>, reports: Map<String, Set<String>>, reportedDecks: List<CustomDeck>): List<ReviewItem> =
    (reportedDecks.filter { it.status == DeckStatus.APPROVED } + pending).distinctBy { it.id }
        .map { ReviewItem(it, reports[it.id].orEmpty()) }
        .sortedByDescending { it.reported.isNotEmpty() }

/** [DeckReview] on Firestore, following the signed-in [user]. */
@OptIn(ExperimentalCoroutinesApi::class)
class FirestoreDeckReview(
    private val user: StateFlow<AuthUser?>,
    scope: CoroutineScope,
    private val db: FirebaseFirestore = Firebase.firestore,
) : DeckReview {

    /** `deckReports/{deckId}_{reporter}`: one per person and deck. */
    @Serializable
    private class ReportDocument(val deckId: String, val cardId: String, val reporter: String)

    private val decks get() = db.collection("customDecks")
    private val reports get() = db.collection("deckReports")

    override val isAdmin: StateFlow<Boolean> = user
        .flatMapLatest { u ->
            if (u == null || u.isAnonymous) flowOf(false)
            else db.collection("admins").document(u.uid).snapshots.map { it.exists }.catch { emit(false) }
        }
        .stateIn(scope, SharingStarted.Eagerly, false)

    override val queue: StateFlow<List<ReviewItem>> = isAdmin
        .flatMapLatest { if (it) adminQueue() else flowOf(emptyList()) }
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private fun adminQueue(): Flow<List<ReviewItem>> {
        val pending = decks.where { "status" equalTo DeckStatus.PENDING.name }.snapshots
            .map { snapshot -> snapshot.documents.mapNotNull { it.toDeck() } }
        val reported = reports.snapshots.map { snapshot ->
            val byDeck = snapshot.documents.mapNotNull { runCatching { it.data<ReportDocument>() }.getOrNull() }
                .groupBy({ it.deckId }, { it.cardId }).mapValues { it.value.toSet() }
            byDeck to byDeck.keys.mapNotNull { id ->
                val doc = runCatching { decks.document(id).get() }.getOrNull()
                // The owner deleted the deck, so there is nothing left to look at.
                if (doc?.exists == false) runCatching { deleteReports(id) }
                doc?.toDeck()
            }
        }
        return combine(pending, reported) { waiting, (byDeck, reportedDecks) -> reviewQueue(waiting, byDeck, reportedDecks) }
            .catch { emit(emptyList()) }
    }

    override suspend fun decide(item: ReviewItem, approve: Boolean) {
        val doc = decks.document(item.deck.id)
        val status = if (approve) DeckStatus.APPROVED else DeckStatus.REJECTED
        db.runTransaction {
            check(get(doc).toDeck() == item.deck) { "The deck changed" }
            update(doc, "status" to status.name)
        }
        deleteReports(item.deck.id)
    }

    private suspend fun deleteReports(deckId: String) =
        reports.where { "deckId" equalTo deckId }.get().documents.forEach { it.reference.delete() }

    override suspend fun report(deckId: String, cardId: String) {
        val uid = user.value?.uid ?: error("Not signed in")
        reports.document("${deckId}_$uid").set(ReportDocument(deckId, cardId, uid))
    }
}
