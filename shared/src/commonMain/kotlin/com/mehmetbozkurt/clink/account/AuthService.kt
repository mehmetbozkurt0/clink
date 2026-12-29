package com.mehmetbozkurt.clink.account

import kotlinx.coroutines.flow.StateFlow

/**
 * The signed-in user. Anonymous users are guests (Plan 4); they can't host. [googleName] is the name Google or Apple
 * gave, if any; [hasApple] is true for an account that can sign in with Apple.
 */
data class AuthUser(val uid: String, val isAnonymous: Boolean, val googleName: String?, val hasApple: Boolean = false)

enum class AuthFailure { NETWORK, CANCELLED, RECENT_LOGIN_REQUIRED, OTHER }

class AuthException(val kind: AuthFailure, cause: Throwable? = null) : Exception(kind.name, cause)

/** Sign-in and account operations (spec §4). Every failure surfaces as an [AuthException]. */
interface AuthService {
    val user: StateFlow<AuthUser?>
    suspend fun signInWithGoogle(idToken: String, accessToken: String?)
    suspend fun signInWithApple(token: AppleIdToken.Ok)
    suspend fun signInAnonymously()

    /** Turns the current anonymous guest into a Google account, keeping the same uid. */
    suspend fun linkGoogle(idToken: String)
    suspend fun reauthenticateWithGoogle(idToken: String, accessToken: String?)
    suspend fun reauthenticateWithApple(token: AppleIdToken.Ok)
    suspend fun deleteUser()
    suspend fun signOut()

    /**
     * Fetches a fresh ID token and returns the entitlement ids the RevenueCat extension put in it
     * (`revenueCatEntitlements`). Empty for a signed-out user or an auth without such claims.
     */
    suspend fun refreshClaims(): Set<String> = emptySet()
}
