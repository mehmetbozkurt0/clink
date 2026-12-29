package com.mehmetbozkurt.clink.update

import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.firestore.FirebaseFirestore
import dev.gitlive.firebase.firestore.Source
import dev.gitlive.firebase.firestore.firestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

/** True when this build ([versionCode]) is older than the oldest one still allowed (spec 2026-12-10-forced-update). */
fun mustUpdate(versionCode: Int, minVersionCode: Int?): Boolean = minVersionCode != null && versionCode < minVersionCode

/**
 * The minimum in [field] of `meta/app` (StoreFront.minVersionField), set by hand in Firebase Console; readable without signing in. Null when it is missing,
 * the read fails or takes over 5 s, so a player who is offline is never locked out.
 */
suspend fun fetchMinVersionCode(field: String, db: FirebaseFirestore = Firebase.firestore): Int? = try {
    withTimeoutOrNull(5_000) {
        db.collection("meta").document("app").get(Source.SERVER).get<Long?>(field)?.toInt()
    }
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}
