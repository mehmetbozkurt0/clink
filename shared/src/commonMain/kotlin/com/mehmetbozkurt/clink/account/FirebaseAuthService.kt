package com.mehmetbozkurt.clink.account

import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.FirebaseNetworkException
import dev.gitlive.firebase.auth.AuthCredential
import dev.gitlive.firebase.auth.FirebaseAuth
import dev.gitlive.firebase.auth.FirebaseAuthRecentLoginRequiredException
import dev.gitlive.firebase.auth.FirebaseUser
import dev.gitlive.firebase.auth.GoogleAuthProvider
import dev.gitlive.firebase.auth.OAuthProvider
import dev.gitlive.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withTimeoutOrNull

/** [AuthService] on Firebase Authentication (GitLive SDK). The session survives restarts, so signing in is needed once. */
class FirebaseAuthService(scope: CoroutineScope, private val auth: FirebaseAuth = Firebase.auth) : AuthService {

    /** Apple's name for the user, which Firebase doesn't keep: only for the profile set up right after signing in. */
    private var appleName: String? = null

    override val user: StateFlow<AuthUser?> =
        auth.authStateChanged.map { it?.toAuthUser(appleName) }.stateIn(scope, SharingStarted.Eagerly, auth.currentUser?.toAuthUser())

    override suspend fun signInWithGoogle(idToken: String, accessToken: String?) = signIn(GoogleAuthProvider.credential(idToken, accessToken))

    override suspend fun signInWithApple(token: AppleIdToken.Ok) {
        appleName = token.name
        signIn(token.credential())
    }

    private suspend fun signIn(credential: AuthCredential) = guarded {
        val uid = auth.signInWithCredential(credential).user?.uid
        // [user] follows Firebase's auth events, which arrive a moment later; wait so the caller sees the new user.
        withTimeoutOrNull(USER_WAIT_MILLIS) { user.first { it?.uid == uid } }
    }

    override suspend fun signInAnonymously() = guarded { auth.signInAnonymously() }

    override suspend fun linkGoogle(idToken: String) = guarded {
        current().linkWithCredential(GoogleAuthProvider.credential(idToken, null))
    }

    override suspend fun reauthenticateWithGoogle(idToken: String, accessToken: String?) = guarded {
        current().reauthenticate(GoogleAuthProvider.credential(idToken, accessToken))
    }

    override suspend fun reauthenticateWithApple(token: AppleIdToken.Ok) = guarded { current().reauthenticate(token.credential()) }

    override suspend fun deleteUser() = guarded { current().delete() }

    override suspend fun signOut() = guarded {
        auth.signOut()
        appleName = null
    }

    override suspend fun refreshClaims(): Set<String> {
        val claims = auth.currentUser?.getIdTokenResult(true)?.claims ?: return emptySet()
        return (claims[ENTITLEMENTS_CLAIM] as? List<*>)?.filterIsInstance<String>()?.toSet() ?: emptySet()
    }

    private fun current(): FirebaseUser = auth.currentUser ?: throw AuthException(AuthFailure.OTHER)

    /** Maps Firebase errors to [AuthFailure]; cancellation passes through. */
    private suspend fun guarded(block: suspend () -> Any?) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: AuthException) {
            throw e
        } catch (e: FirebaseAuthRecentLoginRequiredException) {
            throw AuthException(AuthFailure.RECENT_LOGIN_REQUIRED, e)
        } catch (e: FirebaseNetworkException) {
            throw AuthException(AuthFailure.NETWORK, e)
        } catch (e: Exception) {
            throw AuthException(AuthFailure.OTHER, e)
        }
    }
}

private const val USER_WAIT_MILLIS = 5_000L

/** The custom claim the RevenueCat Firebase extension sets; firebase/firestore.rules reads the same name. */
private const val ENTITLEMENTS_CLAIM = "revenueCatEntitlements"

private const val APPLE = "apple.com"

private fun AppleIdToken.Ok.credential(): AuthCredential = OAuthProvider.credential(APPLE, idToken = idToken, rawNonce = rawNonce)

private fun FirebaseUser.toAuthUser(appleName: String? = null) = AuthUser(
    uid = uid,
    isAnonymous = isAnonymous,
    googleName = displayName?.ifBlank { null } ?: appleName,
    hasApple = providerData.any { it.providerId == APPLE },
)
