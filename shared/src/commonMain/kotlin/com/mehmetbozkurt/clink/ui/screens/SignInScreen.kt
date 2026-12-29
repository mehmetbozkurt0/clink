package com.mehmetbozkurt.clink.ui.screens

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.mehmetbozkurt.clink.LocalAppContainer
import com.mehmetbozkurt.clink.account.AppleIdToken
import com.mehmetbozkurt.clink.account.AppleSignIn
import com.mehmetbozkurt.clink.account.AuthException
import com.mehmetbozkurt.clink.account.AuthFailure
import com.mehmetbozkurt.clink.account.AuthService
import com.mehmetbozkurt.clink.account.GoogleIdToken
import com.mehmetbozkurt.clink.account.GoogleIdTokenProvider
import com.mehmetbozkurt.clink.resources.Res
import com.mehmetbozkurt.clink.resources.err_network
import com.mehmetbozkurt.clink.resources.err_no_google_account
import com.mehmetbozkurt.clink.resources.err_signin_failed
import com.mehmetbozkurt.clink.resources.signin_android_note
import com.mehmetbozkurt.clink.resources.signin_apple
import com.mehmetbozkurt.clink.resources.signin_body
import com.mehmetbozkurt.clink.resources.signin_google
import com.mehmetbozkurt.clink.resources.signin_title
import com.mehmetbozkurt.clink.ui.components.ClinkButton
import com.mehmetbozkurt.clink.ui.components.PrimaryButton
import com.mehmetbozkurt.clink.ui.components.TopBar
import com.mehmetbozkurt.clink.ui.components.TopBarNav
import com.mehmetbozkurt.clink.ui.theme.ClinkColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Sign-in (spec §4): the host needs an account: Google, or on iOS also Apple. While the account picker is open the
 * buttons can't be tapped again; cancelling the picker shows nothing, other failures show a short reason in amber.
 */
@Composable
fun SignInScreen(onSignedIn: () -> Unit, onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<StringResource?>(null) }

    fun start(signIn: suspend () -> SignInResult) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            val result = signIn()
            busy = false
            when (result) {
                SignInResult.SignedIn -> onSignedIn()
                SignInResult.Cancelled -> Unit
                is SignInResult.Failed -> error = result.message
            }
        }
    }

    ScreenColumn {
        TopBar(navigation = TopBarNav.Back, onNavigate = onBack)
        ScreenTitle(stringResource(Res.string.signin_title))
        Text(text = stringResource(Res.string.signin_body), color = ClinkColors.Paper, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.weight(1f))
        error?.let { Text(text = stringResource(it), color = ClinkColors.Amber, style = MaterialTheme.typography.bodyMedium) }
        container.apple?.let { apple ->
            // Purchases belong to the account, and Android has no Apple sign-in.
            Text(text = stringResource(Res.string.signin_android_note), color = ClinkColors.Muted, style = MaterialTheme.typography.bodyMedium)
            AppleButton(enabled = !busy) { start { signIn(apple, container.auth) } }
        }
        PrimaryButton(
            text = stringResource(Res.string.signin_google),
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
            onClick = { start { signIn(container.googleIdTokens, container.auth) } },
        )
    }
}

/** Black on white with Apple's logo, as Apple asks of a sign-in button; the logo is a character of the iPhone's own font. */
@Composable
private fun AppleButton(enabled: Boolean, onClick: () -> Unit) {
    ClinkButton(
        text = "\uF8FF " + stringResource(Res.string.signin_apple),
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
        container = Color.White,
        content = Color.Black,
        shadow = ClinkColors.Pink,
    )
}

private sealed interface SignInResult {
    data object SignedIn : SignInResult
    data object Cancelled : SignInResult
    data class Failed(val message: StringResource) : SignInResult
}

private suspend fun signIn(tokens: GoogleIdTokenProvider, auth: AuthService): SignInResult =
    when (val token = tokens.request()) {
        GoogleIdToken.Cancelled -> SignInResult.Cancelled
        GoogleIdToken.NoAccount -> SignInResult.Failed(Res.string.err_no_google_account)
        GoogleIdToken.NoNetwork -> SignInResult.Failed(Res.string.err_network)
        is GoogleIdToken.Failed -> SignInResult.Failed(Res.string.err_signin_failed)
        is GoogleIdToken.Ok -> inFirebase { auth.signInWithGoogle(token.idToken, token.accessToken) }
    }

private suspend fun signIn(apple: AppleSignIn, auth: AuthService): SignInResult =
    when (val token = apple.request()) {
        AppleIdToken.Cancelled -> SignInResult.Cancelled
        is AppleIdToken.Failed -> SignInResult.Failed(Res.string.err_signin_failed)
        is AppleIdToken.Ok -> inFirebase { auth.signInWithApple(token) }
    }

private suspend fun inFirebase(signIn: suspend () -> Unit): SignInResult = try {
    signIn()
    SignInResult.SignedIn
} catch (e: CancellationException) {
    throw e
} catch (e: AuthException) {
    SignInResult.Failed(if (e.kind == AuthFailure.NETWORK) Res.string.err_network else Res.string.err_signin_failed)
}
