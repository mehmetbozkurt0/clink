package com.mehmetbozkurt.clink.ui.settings

import com.mehmetbozkurt.clink.resources.cd_store
import com.mehmetbozkurt.clink.purchase.RestoreResult
import com.mehmetbozkurt.clink.purchase.restorePurchases
import com.mehmetbozkurt.clink.purchase.canWriteDecks
import com.mehmetbozkurt.clink.resources.own_decks
import com.mehmetbozkurt.clink.resources.privacy_link
import com.mehmetbozkurt.clink.resources.review_settings
import com.mehmetbozkurt.clink.resources.terms_link
import com.mehmetbozkurt.clink.resources.settings_hidden_cards
import com.mehmetbozkurt.clink.ui.purchase.RestoreRow
import com.mehmetbozkurt.clink.ui.components.TapeLabel
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mehmetbozkurt.clink.LocalAppContainer
import com.mehmetbozkurt.clink.account.AccountSession
import com.mehmetbozkurt.clink.account.Avatars
import com.mehmetbozkurt.clink.account.DeleteResult
import com.mehmetbozkurt.clink.account.reauthenticate
import com.mehmetbozkurt.clink.account.deleteAccount
import com.mehmetbozkurt.clink.prefs.AppLanguage
import com.mehmetbozkurt.clink.purchase.PLUS_PICKS
import com.mehmetbozkurt.clink.purchase.picksLeft
import com.mehmetbozkurt.clink.resources.Res
import com.mehmetbozkurt.clink.resources.account_delete
import com.mehmetbozkurt.clink.resources.account_sign_out
import com.mehmetbozkurt.clink.resources.cancel
import com.mehmetbozkurt.clink.resources.cd_edit_profile
import com.mehmetbozkurt.clink.resources.delete_body
import com.mehmetbozkurt.clink.resources.delete_body_apple
import com.mehmetbozkurt.clink.resources.delete_confirm
import com.mehmetbozkurt.clink.resources.delete_title
import com.mehmetbozkurt.clink.resources.err_delete_failed
import com.mehmetbozkurt.clink.resources.home_plus_badge
import com.mehmetbozkurt.clink.resources.how_to_play
import com.mehmetbozkurt.clink.resources.ic_edit
import com.mehmetbozkurt.clink.resources.language_de
import com.mehmetbozkurt.clink.resources.language_en
import com.mehmetbozkurt.clink.resources.language_fr
import com.mehmetbozkurt.clink.resources.language_it
import com.mehmetbozkurt.clink.resources.language_system
import com.mehmetbozkurt.clink.resources.language_tr
import com.mehmetbozkurt.clink.resources.settings_guest
import com.mehmetbozkurt.clink.resources.settings_guest_name
import com.mehmetbozkurt.clink.resources.settings_haptics
import com.mehmetbozkurt.clink.resources.settings_how_to_join
import com.mehmetbozkurt.clink.resources.settings_language
import com.mehmetbozkurt.clink.resources.settings_plus_get
import com.mehmetbozkurt.clink.resources.settings_plus_lifetime
import com.mehmetbozkurt.clink.resources.settings_plus_manage
import com.mehmetbozkurt.clink.resources.settings_plus_monthly
import com.mehmetbozkurt.clink.resources.settings_plus_picks
import com.mehmetbozkurt.clink.resources.settings_restore_done
import com.mehmetbozkurt.clink.resources.settings_restore_failed
import com.mehmetbozkurt.clink.resources.settings_restore_pending
import com.mehmetbozkurt.clink.resources.settings_section_account
import com.mehmetbozkurt.clink.resources.settings_section_game
import com.mehmetbozkurt.clink.resources.settings_section_help
import com.mehmetbozkurt.clink.resources.settings_section_plus
import com.mehmetbozkurt.clink.resources.settings_sign_in
import com.mehmetbozkurt.clink.resources.settings_signed_in_apple
import com.mehmetbozkurt.clink.resources.settings_signed_in_google
import com.mehmetbozkurt.clink.resources.settings_title
import com.mehmetbozkurt.clink.resources.settings_version
import com.mehmetbozkurt.clink.ui.components.AvatarBadge
import com.mehmetbozkurt.clink.ui.components.Poster
import com.mehmetbozkurt.clink.ui.components.PRIVACY_URL
import com.mehmetbozkurt.clink.ui.components.PosterDialog
import com.mehmetbozkurt.clink.ui.components.TERMS_URL
import com.mehmetbozkurt.clink.ui.components.PrimaryButton
import com.mehmetbozkurt.clink.ui.components.SecondaryButton
import com.mehmetbozkurt.clink.ui.components.TopBar
import com.mehmetbozkurt.clink.ui.components.TopBarNav
import com.mehmetbozkurt.clink.ui.components.WallChip
import com.mehmetbozkurt.clink.ui.screens.ScreenColumn
import com.mehmetbozkurt.clink.ui.screens.ScreenTitle
import com.mehmetbozkurt.clink.ui.theme.ClinkColors
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** Google Play's page for managing this app's subscription. */
private const val SUBSCRIPTIONS_URL = "https://play.google.com/store/account/subscriptions?package=com.mehmetbozkurt.clink"

/**
 * Settings (spec 2026-11-24-home-and-settings §5): the profile card, with a sign-in button under it for a guest,
 * language and haptics, the two tours, and — for a
 * signed-in host only — sign out and delete (deleting asks first, then the user confirms by signing in with Google or
 * Apple again; cancelling deletes nothing). The version sits at the end.
 */
@Composable
fun SettingsScreen(
    session: AccountSession,
    onEditProfile: () -> Unit,
    onPlayTour: () -> Unit,
    onJoinTour: () -> Unit,
    onSignedOut: () -> Unit,
    onDeleted: () -> Unit,
    onBack: () -> Unit,
    onSignIn: () -> Unit,
    onClinkPlus: () -> Unit = {},
    onHiddenCards: () -> Unit = {},
    onMyDecks: () -> Unit = {},
    onDeckReview: () -> Unit = {},
) {
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    val user by container.auth.user.collectAsState()
    // An account with both Google and Apple is an Apple one here, so deleting it can end Clink's access at Apple too.
    val apple = container.apple?.takeIf { user?.hasApple == true }
    val prefs by container.prefs.prefs.collectAsState()
    val entitlements by container.entitlements.collectAsState()
    val ownDecks by container.customDecks.decks.collectAsState()
    val isAdmin by container.deckReview.isAdmin.collectAsState()
    val reviewQueue by container.deckReview.queue.collectAsState()
    val playerReports by container.playerReports.queue.collectAsState()
    val customer by container.billing.customer.collectAsState()
    val library by container.content.library.collectAsState()
    val hiddenCount = hiddenCardTexts(prefs, library, Locale.current.language).size
    var restoreResult by remember { mutableStateOf<RestoreResult?>(null) }
    // Android restarts the screen in the new language; iOS keeps it, so the choice is read again.
    val language = remember(Locale.current) { container.language.current() }
    var busy by remember { mutableStateOf(false) }
    var askDelete by remember { mutableStateOf(false) }
    var deleteFailed by remember { mutableStateOf(false) }

    ScreenColumn {
        TopBar(navigation = TopBarNav.Back, onNavigate = onBack)
        ScreenTitle(stringResource(Res.string.settings_title))
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ProfileCardView(profileCard(user, session.profile, prefs), withApple = apple != null, plus = entitlements.plus, onEdit = onEditProfile, enabled = !busy)
            if (!showsAccountSection(user)) {
                PrimaryButton(text = stringResource(Res.string.settings_sign_in), modifier = Modifier.fillMaxWidth(), onClick = onSignIn)
            }

            SectionLabel(Res.string.settings_section_game)
            Column(modifier = Modifier.fillMaxWidth().raisedRow(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(Res.string.settings_language), color = ClinkColors.Paper, style = MaterialTheme.typography.bodyLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Nothing chosen yet reads as SYSTEM, and the app is in the default until something is: mark that one.
                val chosen = language.takeIf { it != AppLanguage.SYSTEM } ?: AppLanguage.DEFAULT
                AppLanguage.offered.forEach { option ->
                    val label = when (option) {
                        AppLanguage.SYSTEM -> Res.string.language_system
                        AppLanguage.TURKISH -> Res.string.language_tr
                        AppLanguage.ENGLISH -> Res.string.language_en
                        AppLanguage.GERMAN -> Res.string.language_de
                        AppLanguage.ITALIAN -> Res.string.language_it
                        AppLanguage.FRENCH -> Res.string.language_fr
                    }
                    WallChip(
                        text = stringResource(label),
                        selected = option == chosen,
                        onClick = { if (option != chosen) container.language.set(option) },
                    )
                }
            }
            }
            // The whole row is one labelled switch, so screen readers hear "Haptics, on" and the text is tappable too.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RowShape)
                    .toggleable(
                        value = prefs.hapticsOn,
                        role = Role.Switch,
                        onValueChange = { on -> scope.launch { container.prefs.update { it.copy(hapticsOn = on) } } },
                    )
                    .raisedRow(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(Res.string.settings_haptics),
                    modifier = Modifier.weight(1f),
                    color = ClinkColors.Paper,
                    style = MaterialTheme.typography.bodyLarge,
                )
                Switch(
                    checked = prefs.hapticsOn,
                    onCheckedChange = null,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ClinkColors.Ink,
                        checkedTrackColor = ClinkColors.Acid,
                        uncheckedThumbColor = ClinkColors.Muted,
                        uncheckedTrackColor = ClinkColors.WallRaised,
                        uncheckedBorderColor = ClinkColors.Muted,
                    ),
                )
            }

            SectionLabel(Res.string.settings_section_help)
            LinkRow(Res.string.how_to_play, onPlayTour)
            LinkRow(Res.string.settings_how_to_join, onJoinTour)
            LinkRow(Res.string.terms_link) { runCatching { uriHandler.openUri(TERMS_URL) } }
            LinkRow(Res.string.privacy_link) { runCatching { uriHandler.openUri(PRIVACY_URL) } }

            SectionLabel(Res.string.settings_section_plus)
            val status = when {
                entitlements.plus && customer.lifetime -> Res.string.settings_plus_lifetime
                entitlements.plus -> Res.string.settings_plus_monthly
                else -> Res.string.settings_plus_get
            }
            // A monthly subscriber manages the plan in Google Play; anyone else opens the Clink+ screen.
            LinkRow(status) {
                if (entitlements.plus && !customer.lifetime) uriHandler.openUri(SUBSCRIPTIONS_URL) else onClinkPlus()
            }
            if (entitlements.plus) {
                Text(
                    stringResource(Res.string.settings_plus_picks, PLUS_PICKS - entitlements.picksLeft),
                    color = ClinkColors.Muted,
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (!customer.lifetime) LinkRow(Res.string.settings_plus_manage) { uriHandler.openUri(SUBSCRIPTIONS_URL) }
                // Non-Plus players reach the store through "Get Clink+" above.
                LinkRow(Res.string.cd_store, onClinkPlus)
            }
            if (entitlements.canWriteDecks || ownDecks.isNotEmpty()) LinkRow(Res.string.own_decks, onMyDecks)
            if (isAdmin) LinkRow(stringResource(Res.string.review_settings, reviewQueue.size + playerReports.size), onDeckReview)
            if (hiddenCount > 0) LinkRow(stringResource(Res.string.settings_hidden_cards, hiddenCount), onHiddenCards)
            // Purchases belong to a Google account; a guest restores from the store, which signs them in first.
            if (showsAccountSection(user)) {
                RestoreRow(enabled = !busy) {
                    busy = true
                    scope.launch {
                        restoreResult = runCatching {
                            restorePurchases(container.billing, container.auth, container.content)
                        }.getOrDefault(RestoreResult.Failed)
                        busy = false
                    }
                }
            }
            restoreResult?.let { result ->
                Text(
                    stringResource(
                        when (result) {
                            RestoreResult.Restored -> Res.string.settings_restore_done
                            RestoreResult.Pending -> Res.string.settings_restore_pending
                            RestoreResult.Failed -> Res.string.settings_restore_failed
                        },
                    ),
                    color = if (result == RestoreResult.Restored) ClinkColors.Muted else ClinkColors.Amber,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            if (showsAccountSection(user)) {
                SectionLabel(Res.string.settings_section_account)
                if (deleteFailed) {
                    Text(stringResource(Res.string.err_delete_failed), color = ClinkColors.Amber, style = MaterialTheme.typography.bodyMedium)
                }
                SecondaryButton(
                    text = stringResource(Res.string.account_sign_out),
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        if (busy) return@SecondaryButton
                        busy = true
                        scope.launch {
                            runCatching { session.signOut() }
                            busy = false
                            onSignedOut()
                        }
                    },
                )
                // A quiet text button: deleting is rare and shouldn't compete with the main actions.
                Text(
                    text = stringResource(Res.string.account_delete),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable(enabled = !busy, role = Role.Button) { askDelete = true }
                        .wrapContentHeight(Alignment.CenterVertically),
                    color = ClinkColors.Amber,
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center,
                )
            }

            Text(
                text = stringResource(Res.string.settings_version, container.versionName),
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                color = ClinkColors.Muted,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
            )
        }
    }

    if (askDelete) {
        PosterDialog(
            title = stringResource(Res.string.delete_title),
            body = stringResource(if (apple != null) Res.string.delete_body_apple else Res.string.delete_body),
            confirmText = stringResource(Res.string.delete_confirm),
            cancelText = stringResource(Res.string.cancel),
            destructive = true,
            onDismiss = { askDelete = false },
            onConfirm = {
                askDelete = false
                if (busy) return@PosterDialog
                busy = true
                deleteFailed = false
                scope.launch {
                    val result = deleteAccount(container.auth, container.profiles, container.customDecks::deleteAll) {
                        if (apple != null) reauthenticate(apple, container.auth) else reauthenticate(container.googleIdTokens, container.auth)
                    }
                    busy = false
                    when (result) {
                        DeleteResult.DELETED -> onDeleted()
                        DeleteResult.CANCELLED -> Unit
                        DeleteResult.FAILED -> {
                            deleteFailed = true
                            // A delete that timed out may still reach the server; reload the profile on the next Play.
                            session.reset()
                        }
                    }
                }
            },
        )
    }
}

/**
 * Avatar and name on a poster, with who this is underneath and a pencil to edit. A Clink+ owner's card gets a gold
 * border and the gold badge under the name (spec 2026-12-07-store).
 */
@Composable
private fun ProfileCardView(card: ProfileCard, withApple: Boolean, plus: Boolean, onEdit: () -> Unit, enabled: Boolean) {
    val name: String
    val avatar: String?
    val subtitle: StringResource
    when (card) {
        is ProfileCard.Google -> {
            name = card.name
            avatar = card.avatarId
            subtitle = if (withApple) Res.string.settings_signed_in_apple else Res.string.settings_signed_in_google
        }
        is ProfileCard.Guest -> {
            name = card.name ?: stringResource(Res.string.settings_guest_name)
            avatar = card.avatarId
            subtitle = Res.string.settings_guest
        }
    }
    val goldBorder = if (plus) {
        Modifier.rotate(-1f).border(3.dp, ClinkColors.Gold, RoundedCornerShape(6.dp)).padding(5.dp)
    } else {
        Modifier
    }
    Poster(modifier = goldBorder.fillMaxWidth(), rotation = if (plus) 0f else -1f) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            // A guest without a chosen avatar gets the first one, dimmed.
            AvatarBadge(
                avatarId = avatar ?: Avatars.ids.first(),
                name = name,
                size = 64.dp,
                modifier = if (avatar == null) Modifier.alpha(0.45f) else Modifier,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(text = name, color = ClinkColors.Ink, style = MaterialTheme.typography.headlineSmall, maxLines = 1)
                if (plus) {
                    Text(
                        text = stringResource(Res.string.home_plus_badge),
                        color = ClinkColors.Ink,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Black),
                        modifier = Modifier
                            .padding(vertical = 3.dp)
                            .background(ClinkColors.Gold, RoundedCornerShape(12.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
                Text(text = stringResource(subtitle), color = ClinkColors.InkMuted, style = MaterialTheme.typography.bodyMedium)
            }
            val label = stringResource(Res.string.cd_edit_profile)
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onEdit),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(Res.drawable.ic_edit),
                    contentDescription = label,
                    modifier = Modifier.size(24.dp),
                    colorFilter = ColorFilter.tint(ClinkColors.Ink),
                )
            }
        }
    }
}

private val RowShape = RoundedCornerShape(12.dp)

/** A settings row's raised box (spec 2026-12-10-store-clarity: rows that look tappable). */
internal fun Modifier.raisedRow(): Modifier = background(ClinkColors.WallRaised, RowShape).padding(horizontal = 16.dp, vertical = 10.dp)

@Composable
private fun SectionLabel(text: StringResource) {
    TapeLabel(text = stringResource(text), modifier = Modifier.padding(top = 14.dp, bottom = 2.dp))
}

@Composable
private fun LinkRow(text: StringResource, onClick: () -> Unit) = LinkRow(stringResource(text), onClick)

@Composable
private fun LinkRow(text: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RowShape)
            .clickable(role = Role.Button, onClick = onClick)
            .raisedRow(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = text, modifier = Modifier.weight(1f), color = ClinkColors.Paper, style = MaterialTheme.typography.bodyLarge)
        Text(text = "›", color = ClinkColors.Acid, style = MaterialTheme.typography.titleLarge)
    }
}
