package com.mehmetbozkurt.clink.purchase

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

/** [PicksRepository] on `plusPicks/{uid}`, following the signed-in [user]. */
@OptIn(ExperimentalCoroutinesApi::class)
class FirestorePicksRepository(
    private val user: StateFlow<AuthUser?>,
    scope: CoroutineScope,
    private val db: FirebaseFirestore = Firebase.firestore,
) : PicksRepository {

    @Serializable
    private class PicksDocument(val themeIds: List<String>)

    override val picks: StateFlow<List<String>> = user
        .flatMapLatest { u ->
            if (u == null || u.isAnonymous) {
                flowOf(emptyList())
            } else {
                doc(u.uid).snapshots
                    .map { if (it.exists) it.data<PicksDocument>().themeIds else emptyList() }
                    .catch { emit(emptyList()) }
            }
        }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    override suspend fun add(themeId: String) = write(picks.value + themeId)

    override suspend fun clearFreed(freed: List<String>) = write(picks.value - freed.toSet())

    private suspend fun write(themeIds: List<String>) {
        val uid = user.value?.uid ?: error("Not signed in")
        doc(uid).set(PicksDocument(themeIds.distinct()))
    }

    private fun doc(uid: String) = db.collection("plusPicks").document(uid)
}
