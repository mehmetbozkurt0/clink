package com.mehmetbozkurt.clink.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.mehmetbozkurt.clink.LocalAppContainer
import com.mehmetbozkurt.clink.resources.Res
import com.mehmetbozkurt.clink.resources.cancel
import com.mehmetbozkurt.clink.resources.privacy_link
import com.mehmetbozkurt.clink.resources.terms_accept
import com.mehmetbozkurt.clink.resources.terms_body
import com.mehmetbozkurt.clink.resources.terms_link
import com.mehmetbozkurt.clink.resources.terms_title
import com.mehmetbozkurt.clink.ui.theme.ClinkColors
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

const val TERMS_URL = "https://clink-game.com/terms"
const val PRIVACY_URL = "https://clink-game.com/privacy"

/** The rules for what users write, accepted once per phone (spec 2026-12-24-ugc-safety); [onAccepted] runs once it is saved. */
@Composable
internal fun TermsDialog(onAccepted: () -> Unit, onDismiss: () -> Unit) {
    val prefs = LocalAppContainer.current.prefs
    val scope = rememberCoroutineScope()
    Dialog(onDismissRequest = onDismiss) {
        Poster(modifier = Modifier.fillMaxWidth(), rotation = -1f) {
            Text(stringResource(Res.string.terms_title), color = ClinkColors.Ink, style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(Res.string.terms_body), Modifier.padding(top = 10.dp), color = ClinkColors.Ink, style = MaterialTheme.typography.bodyLarge)
            PageLink(stringResource(Res.string.terms_link), TERMS_URL, ClinkColors.Ink)
            PageLink(stringResource(Res.string.privacy_link), PRIVACY_URL, ClinkColors.Ink)
            Column(modifier = Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryButton(
                    text = stringResource(Res.string.terms_accept),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        scope.launch {
                            prefs.update { it.copy(termsAccepted = true) }
                            onAccepted()
                        }
                    },
                )
                ClinkButton(stringResource(Res.string.cancel), onDismiss, Modifier.fillMaxWidth(), true, ClinkColors.Paper, ClinkColors.Ink)
            }
        }
    }
}

@Composable
internal fun PageLink(text: String, url: String, color: Color) {
    val uriHandler = LocalUriHandler.current
    Text(
        text = text,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button) { runCatching { uriHandler.openUri(url) } }
            .wrapContentHeight(Alignment.CenterVertically),
        color = color,
        style = MaterialTheme.typography.labelLarge.copy(textDecoration = TextDecoration.Underline),
    )
}

/** Runs what it is given, asking for the terms first if this phone hasn't accepted them. */
@Composable
internal fun rememberTermsGate(): (() -> Unit) -> Unit {
    val prefs = LocalAppContainer.current.prefs
    var waiting by remember { mutableStateOf<(() -> Unit)?>(null) }
    waiting?.let { action ->
        TermsDialog(onAccepted = { waiting = null; action() }, onDismiss = { waiting = null })
    }
    return { action -> if (prefs.prefs.value.termsAccepted) action() else waiting = action }
}
