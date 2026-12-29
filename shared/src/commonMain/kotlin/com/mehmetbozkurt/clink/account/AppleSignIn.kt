package com.mehmetbozkurt.clink.account

/** Sign in with Apple; only iOS has it. */
interface AppleSignIn {
    suspend fun request(): AppleIdToken

    /**
     * Ends Clink's access to the user's Apple account, which Apple requires when an account is deleted. Needs the
     * [AppleIdToken.Ok.authorizationCode] of a sign-in from the last few minutes, and the user still signed in.
     */
    suspend fun revoke(authorizationCode: String): Boolean
}

sealed interface AppleIdToken {
    /** [rawNonce] proves to Firebase that the token was made for this sign-in. Apple sends [name] only the first time. */
    data class Ok(val idToken: String, val rawNonce: String, val authorizationCode: String, val name: String?) : AppleIdToken
    data object Cancelled : AppleIdToken
    data class Failed(val message: String) : AppleIdToken
}
