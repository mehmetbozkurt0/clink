package com.mehmetbozkurt.clink.online

import com.mehmetbozkurt.clink.account.AuthUser
import dev.gitlive.firebase.Firebase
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
import kotlinx.serialization.Serializable

/** Another player and what they wrote; [text] is null when the player is meant, not a text. */
data class PlayerText(val uid: String, val name: String, val text: String? = null)

/** A report an admin has to look at. */
data class PlayerReport(val id: String, val about: PlayerText)

/** Reporting players and what they write in online rooms (spec 2026-12-24-ugc-safety). */
interface PlayerReports {
    /** The open reports; always empty for anyone but an admin. */
    val queue: StateFlow<List<PlayerReport>>

    /** Anyone signed in, guests too. */
    suspend fun report(about: PlayerText)

    /** Admin: the report was looked at. */
    suspend fun close(id: String)
}

/** The messages to show: none from [blocked] players. */
fun List<ChatMessage>.without(blocked: Set<String>): List<ChatMessage> = filter { it.uid !in blocked }

/** [PlayerReports] on Firestore, following the signed-in [user]. */
@OptIn(ExperimentalCoroutinesApi::class)
class FirestorePlayerReports(
    private val user: StateFlow<AuthUser?>,
    isAdmin: StateFlow<Boolean>,
    scope: CoroutineScope,
    db: FirebaseFirestore = Firebase.firestore,
) : PlayerReports {

    /** `playerReports/{id}`; [text] is empty when the player was reported, not a text. */
    @Serializable
    private class ReportDocument(val reporter: String, val reported: String, val name: String, val text: String)

    private val reports = db.collection("playerReports")

    override val queue: StateFlow<List<PlayerReport>> = isAdmin
        .flatMapLatest { admin ->
            if (!admin) {
                flowOf(emptyList())
            } else {
                reports.snapshots.map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        val report = runCatching { doc.data<ReportDocument>() }.getOrNull() ?: return@mapNotNull null
                        PlayerReport(doc.id, PlayerText(report.reported, report.name, report.text.ifEmpty { null }))
                    }
                }.catch { emit(emptyList()) }
            }
        }
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList())

    override suspend fun report(about: PlayerText) {
        val uid = user.value?.uid ?: error("Not signed in")
        reports.add(ReportDocument(uid, about.uid, about.name, about.text.orEmpty()))
    }

    override suspend fun close(id: String) = reports.document(id).delete()
}
