package com.mehmetbozkurt.clink.ui.online

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.mehmetbozkurt.clink.LocalAppContainer
import com.mehmetbozkurt.clink.online.PlayerText
import com.mehmetbozkurt.clink.resources.Res
import com.mehmetbozkurt.clink.resources.block_note
import com.mehmetbozkurt.clink.resources.block_player
import com.mehmetbozkurt.clink.resources.cancel
import com.mehmetbozkurt.clink.resources.ok
import com.mehmetbozkurt.clink.resources.report_confirm
import com.mehmetbozkurt.clink.resources.report_failed
import com.mehmetbozkurt.clink.resources.report_thanks
import com.mehmetbozkurt.clink.resources.unblock_player
import com.mehmetbozkurt.clink.ui.components.ClinkButton
import com.mehmetbozkurt.clink.ui.components.Poster
import com.mehmetbozkurt.clink.ui.components.PosterDialog
import com.mehmetbozkurt.clink.ui.components.PrimaryButton
import com.mehmetbozkurt.clink.ui.components.SecondaryButton
import com.mehmetbozkurt.clink.ui.theme.ClinkColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Opens the menu of another player: report what they wrote (or them), block or unblock (spec 2026-12-24-ugc-safety). */
@Composable
internal fun rememberPlayerMenu(): (PlayerText) -> Unit {
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    val prefs by container.prefs.prefs.collectAsState()
    var open by remember { mutableStateOf<PlayerText?>(null) }
    var answer by remember { mutableStateOf<StringResource?>(null) }

    open?.let { about ->
        val blocked = about.uid in prefs.blockedPlayers
        Dialog(onDismissRequest = { open = null }) {
            Poster(modifier = Modifier.fillMaxWidth(), rotation = -1f) {
                Text(text = about.name, color = ClinkColors.Ink, style = MaterialTheme.typography.headlineSmall)
                about.text?.let {
                    Text(text = "“$it”", modifier = Modifier.padding(top = 10.dp), color = ClinkColors.Ink, style = MaterialTheme.typography.bodyLarge, maxLines = 4)
                }
                Text(
                    text = stringResource(Res.string.block_note),
                    modifier = Modifier.padding(top = 10.dp, bottom = 20.dp),
                    color = ClinkColors.InkMuted,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PrimaryButton(
                        text = stringResource(Res.string.report_confirm),
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            open = null
                            scope.launch {
                                answer = try {
                                    container.playerReports.report(about)
                                    Res.string.report_thanks
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (_: Exception) {
                                    Res.string.report_failed
                                }
                            }
                        },
                    )
                    SecondaryButton(
                        text = stringResource(if (blocked) Res.string.unblock_player else Res.string.block_player),
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            open = null
                            scope.launch {
                                container.prefs.update {
                                    it.copy(blockedPlayers = if (blocked) it.blockedPlayers - about.uid else it.blockedPlayers + about.uid)
                                }
                            }
                        },
                    )
                    ClinkButton(stringResource(Res.string.cancel), { open = null }, Modifier.fillMaxWidth(), true, ClinkColors.Paper, ClinkColors.Ink)
                }
            }
        }
    }
    answer?.let {
        PosterDialog(
            title = stringResource(it),
            confirmText = stringResource(Res.string.ok),
            cancelText = null,
            onConfirm = { answer = null },
            onDismiss = { answer = null },
        )
    }
    return { open = it }
}
