package com.mehmetbozkurt.clink.account

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class ReauthenticateTest {
    /** What the fakes were asked to do, in order. */
    private val calls = mutableListOf<String>()
    private val appleToken = AppleIdToken.Ok(idToken = "id", rawNonce = "nonce", authorizationCode = "code", name = null)

    private inner class FakeAuth(val refuses: Boolean = false) : AuthService {
        override val user = MutableStateFlow<AuthUser?>(AuthUser("u1", isAnonymous = false, googleName = null, hasApple = true))
        override suspend fun signInWithGoogle(idToken: String, accessToken: String?) = Unit
        override suspend fun signInWithApple(token: AppleIdToken.Ok) = Unit
        override suspend fun signInAnonymously() = Unit
        override suspend fun linkGoogle(idToken: String) = Unit
        override suspend fun reauthenticateWithGoogle(idToken: String, accessToken: String?) = reauth("google $idToken $accessToken")
        override suspend fun reauthenticateWithApple(token: AppleIdToken.Ok) = reauth("apple ${token.idToken} ${token.rawNonce}")
        override suspend fun deleteUser() {
            calls += "delete"
        }
        override suspend fun signOut() = Unit

        private fun reauth(call: String) {
            calls += call
            if (refuses) throw AuthException(AuthFailure.OTHER)
        }
    }

    private inner class FakeApple(val token: AppleIdToken, val revokes: Boolean = true) : AppleSignIn {
        override suspend fun request() = token
        override suspend fun revoke(authorizationCode: String): Boolean {
            calls += "revoke $authorizationCode"
            return revokes
        }
    }

    private class FakeProfiles : ProfileRepository {
        val stored = mutableMapOf("u1" to Profile("Ada", "cat"))
        override suspend fun load(uid: String) = stored[uid]
        override suspend fun save(uid: String, profile: Profile) {
            stored[uid] = profile
        }
        override suspend fun delete(uid: String) {
            stored.remove(uid)
        }
    }

    @Test
    fun googleConfirmsWithBothTokens() = runTest {
        assertEquals(ReauthResult.DONE, reauthenticate({ GoogleIdToken.Ok("id", "access") }, FakeAuth()))
        assertEquals(listOf("google id access"), calls)
    }

    @Test
    fun googleWithoutATokenAsksNothingOfFirebase() = runTest {
        assertEquals(ReauthResult.CANCELLED, reauthenticate({ GoogleIdToken.Cancelled }, FakeAuth()))
        for (token in listOf(GoogleIdToken.NoAccount, GoogleIdToken.NoNetwork, GoogleIdToken.Failed("x"))) {
            assertEquals(ReauthResult.FAILED, reauthenticate({ token }, FakeAuth()), "$token")
        }
        assertEquals(emptyList(), calls)
    }

    @Test
    fun googleRefusedByFirebaseFails() = runTest {
        assertEquals(ReauthResult.FAILED, reauthenticate({ GoogleIdToken.Ok("id", "access") }, FakeAuth(refuses = true)))
    }

    @Test
    fun appleConfirmsThenRevokes() = runTest {
        assertEquals(ReauthResult.DONE, reauthenticate(FakeApple(appleToken), FakeAuth()))
        assertEquals(listOf("apple id nonce", "revoke code"), calls)
    }

    @Test
    fun appleThatCannotRevokeFails() = runTest {
        assertEquals(ReauthResult.FAILED, reauthenticate(FakeApple(appleToken, revokes = false), FakeAuth()))
    }

    // The wrong Apple account must not lose its access.
    @Test
    fun appleRefusedByFirebaseRevokesNothing() = runTest {
        assertEquals(ReauthResult.FAILED, reauthenticate(FakeApple(appleToken), FakeAuth(refuses = true)))
        assertEquals(listOf("apple id nonce"), calls)
    }

    @Test
    fun appleWithoutATokenTouchesNothing() = runTest {
        assertEquals(ReauthResult.CANCELLED, reauthenticate(FakeApple(AppleIdToken.Cancelled), FakeAuth()))
        assertEquals(ReauthResult.FAILED, reauthenticate(FakeApple(AppleIdToken.Failed("x")), FakeAuth()))
        assertEquals(emptyList(), calls)
    }

    @Test
    fun accountStaysWhenAppleCannotRevoke() = runTest {
        val auth = FakeAuth()
        val profiles = FakeProfiles()
        assertEquals(DeleteResult.FAILED, deleteAccount(auth, profiles) { reauthenticate(FakeApple(appleToken, revokes = false), auth) })
        assertNotNull(profiles.stored["u1"])
        assertNotNull(auth.user.value)
        assertEquals(false, "delete" in calls)
    }
}
