package com.mehmetbozkurt.clink.account

/** Asks the platform for a Google ID token (Android: Credential Manager's account picker, iOS: Google's page). */
fun interface GoogleIdTokenProvider {
    suspend fun request(): GoogleIdToken
}

sealed interface GoogleIdToken {
    /** Firebase on iOS also needs the [accessToken]; Android has none and doesn't. */
    data class Ok(val idToken: String, val accessToken: String? = null) : GoogleIdToken
    data object Cancelled : GoogleIdToken
    data object NoAccount : GoogleIdToken
    data object NoNetwork : GoogleIdToken
    data class Failed(val message: String) : GoogleIdToken
}
