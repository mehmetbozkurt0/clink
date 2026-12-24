package com.mehmetbozkurt.clink.ui.online

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.toUpperCase
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.mehmetbozkurt.clink.LocalAppContainer
import com.mehmetbozkurt.clink.content.DeckChoice
import com.mehmetbozkurt.clink.content.Level
import com.mehmetbozkurt.clink.content.Theme
import com.mehmetbozkurt.clink.content.displayLevel
import com.mehmetbozkurt.clink.content.isMix
import com.mehmetbozkurt.clink.game.GameId
import com.mehmetbozkurt.clink.game.PlayerNames
import com.mehmetbozkurt.clink.game.availableIn
import com.mehmetbozkurt.clink.online.HostStatus
import com.mehmetbozkurt.clink.online.LobbyExit
import com.mehmetbozkurt.clink.online.LobbyMeta
import com.mehmetbozkurt.clink.online.LobbySession
import com.mehmetbozkurt.clink.online.LobbySnapshot
import com.mehmetbozkurt.clink.online.LobbyStatus
import com.mehmetbozkurt.clink.online.Member
import com.mehmetbozkurt.clink.online.PlayerText
import com.mehmetbozkurt.clink.online.PoolDeck
import com.mehmetbozkurt.clink.online.without
import com.mehmetbozkurt.clink.online.OnlineAction
import com.mehmetbozkurt.clink.online.SessionState
import com.mehmetbozkurt.clink.online.hostStatus
import com.mehmetbozkurt.clink.online.inviteLink
import com.mehmetbozkurt.clink.online.isPaused
import com.mehmetbozkurt.clink.online.playerOrder
import com.mehmetbozkurt.clink.purchase.DeckAccess
import com.mehmetbozkurt.clink.purchase.canMix
import com.mehmetbozkurt.clink.purchase.deckAccess
import com.mehmetbozkurt.clink.resources.Res
import com.mehmetbozkurt.clink.resources.cancel
import com.mehmetbozkurt.clink.resources.host_reconnecting
import com.mehmetbozkurt.clink.resources.ic_report
import com.mehmetbozkurt.clink.resources.report_or_block
import com.mehmetbozkurt.clink.resources.lobby_alone_hint
import com.mehmetbozkurt.clink.resources.lobby_close_body
import com.mehmetbozkurt.clink.resources.lobby_close_confirm
import com.mehmetbozkurt.clink.resources.lobby_close_title
import com.mehmetbozkurt.clink.resources.lobby_closed
import com.mehmetbozkurt.clink.resources.lobby_code
import com.mehmetbozkurt.clink.resources.lobby_host_badge
import com.mehmetbozkurt.clink.resources.lobby_host_gone
import com.mehmetbozkurt.clink.resources.lobby_invite
import com.mehmetbozkurt.clink.resources.lobby_invite_text
import com.mehmetbozkurt.clink.resources.lobby_leave_confirm
import com.mehmetbozkurt.clink.resources.lobby_leave_title
import com.mehmetbozkurt.clink.resources.lobby_need_players
import com.mehmetbozkurt.clink.resources.lobby_outage_closed
import com.mehmetbozkurt.clink.resources.lobby_pick_pair
import com.mehmetbozkurt.clink.resources.lobby_players
import com.mehmetbozkurt.clink.resources.lobby_remove_confirm
import com.mehmetbozkurt.clink.resources.lobby_remove_title
import com.mehmetbozkurt.clink.resources.lobby_removed
import com.mehmetbozkurt.clink.resources.lobby_start
import com.mehmetbozkurt.clink.resources.lobby_title
import com.mehmetbozkurt.clink.resources.lobby_waiting_start
import com.mehmetbozkurt.clink.resources.mix_decks
import com.mehmetbozkurt.clink.resources.night_summary
import com.mehmetbozkurt.clink.resources.offline_banner
import com.mehmetbozkurt.clink.resources.ok
import com.mehmetbozkurt.clink.ui.components.AdultConfirmDialog
import com.mehmetbozkurt.clink.ui.components.AvatarBadge
import com.mehmetbozkurt.clink.ui.components.CardButton
import com.mehmetbozkurt.clink.ui.components.EndGameDialog
import com.mehmetbozkurt.clink.ui.components.LocalMixedDeck
import com.mehmetbozkurt.clink.ui.components.LocalReportCard
import com.mehmetbozkurt.clink.ui.components.PosterDialog
import com.mehmetbozkurt.clink.ui.components.PrimaryButton
import com.mehmetbozkurt.clink.ui.components.SecondaryButton
import com.mehmetbozkurt.clink.ui.components.TopBar
import com.mehmetbozkurt.clink.ui.components.TopBarNav
import com.mehmetbozkurt.clink.ui.components.WaitingLabel
import com.mehmetbozkurt.clink.ui.components.WallChip
import com.mehmetbozkurt.clink.ui.components.needsAdultConfirmation
import com.mehmetbozkurt.clink.ui.purchase.localized
import com.mehmetbozkurt.clink.ui.purchase.rememberHideCard
import com.mehmetbozkurt.clink.ui.screens.ScreenColumn
import com.mehmetbozkurt.clink.ui.screens.ScreenTitle
import com.mehmetbozkurt.clink.ui.screens.icon
import com.mehmetbozkurt.clink.ui.screens.title
import com.mehmetbozkurt.clink.ui.theme.ClinkColors
import com.mehmetbozkurt.clink.ui.theme.ClinkFonts
import com.mehmetbozkurt.clink.ui.theme.color
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The online room: the lobby while no game runs, the game while one does (spec §5). Guests follow the host's
 * lobby status, so nobody has to navigate. [onExit] leaves the screen once this phone is out of the lobby.
 */
@Composable
fun OnlineRoomScreen(onExit: () -> Unit, onSeePlus: () -> Unit = {}, onNight: () -> Unit = {}) {
    val session = LocalAppContainer.current.lobbies.active.collectAsState().value
    if (session == null) {
        LaunchedEffect(Unit) { onExit() }
        return
    }
    OnlineRoom(session, onExit, onSeePlus, onNight)
}

@Composable
private fun OnlineRoom(session: LobbySession, onExit: () -> Unit, onSeePlus: () -> Unit, onNight: () -> Unit) {
    val snapshot by session.snapshot.collectAsState()
    val exit by session.exit.collectAsState()
    val offline by session.offline.collectAsState()
    val allMessages by session.chat.collectAsState()
    val prefs by LocalAppContainer.current.prefs.prefs.collectAsState()
    val messages = allMessages.without(prefs.blockedPlayers)
    val openMenu = rememberPlayerMenu()
    val present by session.present.collectAsState()
    val pool by session.pool.collectAsState()
    val scope = rememberCoroutineScope()
    var chatOpen by rememberSaveable { mutableStateOf(false) }
    // By id, not count: the chat keeps only the last 100 messages, so the count stops growing.
    var lastRead by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmLeave by remember { mutableStateOf(false) }
    var confirmEnd by remember { mutableStateOf(false) }
    // Ticks once a second so the host-reconnecting countdown counts down.
    val now by produceState(session.now()) {
        while (true) {
            delay(1_000)
            value = session.now()
        }
    }
    val lastMessage = messages.lastOrNull()?.id
    if (chatOpen) lastRead = lastMessage

    val snap = snapshot
    val meta = snap?.meta
    val host = if (meta == null || session.isHost) HostStatus.Online else hostStatus(meta.hostOnline, meta.hostSeenAt, now)
    val playing = isPlaying(meta, snap?.session)

    LaunchedEffect(exit) { if (exit == LobbyExit.LEFT) onExit() }
    // A member already in the room is asked "18+?" too when the host switches to Spicy; saying no leaves.
    var adultOk by remember(session) { mutableStateOf(session.adultConfirmed) }
    val askAdult = !session.isHost && meta?.level?.needsAdultConfirmation() == true && !adultOk
    val farewell: StringResource? = when {
        exit == LobbyExit.CLOSED && !session.isHost -> Res.string.lobby_closed
        exit == LobbyExit.REMOVED -> Res.string.lobby_removed
        exit == LobbyExit.TIMED_OUT -> Res.string.lobby_outage_closed
        host == HostStatus.Gone -> Res.string.lobby_host_gone
        else -> null
    }

    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        onBackCompleted = {
            when {
                chatOpen -> chatOpen = false
                playing && session.isHost -> confirmEnd = true
                else -> confirmLeave = true
            }
        },
    )

    val chatButton: @Composable RowScope.() -> Unit = {
        ChatButton(unread = lastMessage != null && lastMessage != lastRead) { chatOpen = true }
    }
    val avatars = snap?.members.orEmpty().associate { it.uid to it.avatarId }

    Box(modifier = Modifier.fillMaxSize()) {
        when {
            snap == null || meta == null -> Unit
            playing -> CompositionLocalProvider(
                LocalMixedDeck provides snap.session!!.mixed,
                LocalReportCard provides rememberReportCard(snap.session, pool),
            ) {
                val game = snap.session!!
                val seat = game.playerUids.indexOf(session.me.uid).takeIf { it >= 0 }
                val hide = rememberHideCard(onSeePlus) { cardId -> scope.launch { session.hideCard(cardId) } }
                val me = OnlineSeat(seat, session.isHost, hide.takeIf { session.isHost })
                val send: (OnlineAction) -> Unit = { action -> scope.launch { session.send(action) } }
                val onClose = { if (session.isHost) confirmEnd = true else confirmLeave = true }
                when (game.game) {
                    GameId.TRUTH_OR_DARE -> OnlineTruthOrDare(game, me, send, onClose, chatButton)
                    GameId.SPIN_THE_BOTTLE -> OnlineSpinTheBottle(game, me, send, onClose, chatButton) { if (it.uid != session.me.uid) openMenu(it) }
                    GameId.CUP_PONG -> {
                        OnlineCupPong(
                            session = game,
                            me = me,
                            paused = isPaused(game, present),
                            send = send,
                            onBackToLobby = { scope.launch { session.endGame() } },
                            onClose = onClose,
                            topBarExtras = chatButton,
                        )
                    }
                    GameId.MOST_LIKELY_TO -> OnlineMostLikely(
                            session = game,
                            me = me,
                            send = send,
                            onClose = onClose,
                            onBackToLobby = { scope.launch { session.endGame() } },
                            topBarExtras = chatButton,
                        )
                    // Never reached: `playing` is false for a game that doesn't play online.
                    GameId.NEVER_HAVE_I_EVER -> error("${game.game} is not played online")
                }
            }
            else -> Lobby(session, snap, pool, chatButton, onLeave = { confirmLeave = true }, onNight = onNight, onMenu = openMenu)
        }

        // Status chips stack under the top bar: this phone's connection first, then the host's.
        Column(
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 64.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (offline) StatusChip(stringResource(Res.string.offline_banner))
            if (host is HostStatus.Reconnecting) StatusChip(stringResource(Res.string.host_reconnecting, host.secondsLeft))
        }

        AnimatedVisibility(visible = chatOpen, enter = fadeIn() + slideInVertically { it / 3 }, exit = fadeOut() + slideOutVertically { it / 3 }) {
            ChatPanel(
                messages = messages,
                myUid = session.me.uid,
                avatarOf = { avatars[it] },
                onSend = { text -> scope.launch { session.sendChat(text) } },
                onMenu = openMenu,
                onClose = { chatOpen = false },
            )
        }
    }

    if (farewell != null) {
        PosterDialog(
            title = stringResource(farewell),
            confirmText = stringResource(Res.string.ok),
            cancelText = null,
            // Leaving is idempotent, and a lobby that already closed itself would not fire the exit again.
            onConfirm = { session.leave(); onExit() },
            onDismiss = { session.leave(); onExit() },
        )
    } else if (askAdult) {
        AdultConfirmDialog(
            onConfirm = {
                session.adultConfirmed = true
                adultOk = true
            },
            onDismiss = { session.leave() },
        )
    } else if (confirmLeave) {
        PosterDialog(
            title = stringResource(if (session.isHost) Res.string.lobby_close_title else Res.string.lobby_leave_title),
            body = if (session.isHost) stringResource(Res.string.lobby_close_body) else null,
            confirmText = stringResource(if (session.isHost) Res.string.lobby_close_confirm else Res.string.lobby_leave_confirm),
            cancelText = stringResource(Res.string.cancel),
            onConfirm = { confirmLeave = false; session.leave() },
            onDismiss = { confirmLeave = false },
            destructive = true,
        )
    } else if (confirmEnd) {
        EndGameDialog(onConfirm = { confirmEnd = false; scope.launch { session.endGame() } }, onDismiss = { confirmEnd = false })
    }
}

@Composable
private fun StatusChip(text: String) {
    Text(
        text = text,
        modifier = Modifier.background(ClinkColors.Amber, RoundedCornerShape(10.dp)).padding(horizontal = 14.dp, vertical = 8.dp),
        color = ClinkColors.Ink,
        style = MaterialTheme.typography.labelLarge,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Lobby(
    session: LobbySession,
    snap: LobbySnapshot,
    pool: List<PoolDeck>,
    chatButton: @Composable RowScope.() -> Unit,
    onLeave: () -> Unit,
    onNight: () -> Unit,
    onMenu: (PlayerText) -> Unit,
) {
    val container = LocalAppContainer.current
    val meta = snap.meta ?: return
    val scope = rememberCoroutineScope()
    val players = playerOrder(snap.members)
    val present by session.present.collectAsState()
    var pair by rememberSaveable { mutableStateOf(listOf<String>()) }
    var removing by remember { mutableStateOf<Member?>(null) }
    // Decks waiting for the host's 18+ answer before they're set: a Spicy deck, or a mix that gains one.
    var askAdult by remember { mutableStateOf<List<DeckChoice>?>(null) }
    val entitlements by container.entitlements.collectAsState()
    val library by container.content.library.collectAsState()
    val prefs by container.prefs.prefs.collectAsState()
    val theme = meta.theme?.let { id -> library.themes.find { it.id == id } }
    // Clink+ mix mode (spec 2026-12-23-deck-mix): deck chips toggle instead of replacing the choice.
    var mixMode by rememberSaveable { mutableStateOf(meta.decks.isMix) }
    // Off as soon as Clink+ runs out, so the chips never build a mix that won't play.
    val mixing = mixMode && entitlements.canMix

    fun setDecks(decks: List<DeckChoice>) {
        if (decks.any { it.level.needsAdultConfirmation() } && !meta.decks.any { it.level.needsAdultConfirmation() }) {
            askAdult = decks
        } else {
            scope.launch { session.setGame(meta.game, decks) }
        }
    }

    /** A deck chip: in mix mode it joins or leaves the mix (one always stays), otherwise it is the only deck. */
    fun tap(choice: DeckChoice) = when {
        !mixing -> setDecks(listOf(choice))
        choice !in meta.decks -> setDecks(meta.decks + choice)
        meta.decks.size > 1 -> setDecks(meta.decks - choice)
        else -> Unit
    }
    var starting by remember { mutableStateOf(false) }
    var startFailed by remember { mutableStateOf(false) }
    // Cup Pong: the two picked players, if both are still here and present.
    val livePair = pair.filter { uid -> players.any { it.uid == uid && it.uid in present } }
    val ready = players.count { it.uid in present }
    val canStart =
        if (meta.game == GameId.CUP_PONG) livePair.size == 2 || (ready == 2 && pair.isEmpty()) else ready >= meta.game.minPlayers
    // The invite: the code and the link that opens the app (spec §5.1).
    val invite = stringResource(Res.string.lobby_invite_text, session.code, inviteLink(session.code))

    ScreenColumn {
        TopBar(navigation = TopBarNav.Close, onNavigate = onLeave, trailing = chatButton)
        ScreenTitle(meta.game.title(), overline = stringResource(Res.string.lobby_title))
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (session.isHost && players.size == 1) {
                Text(stringResource(Res.string.lobby_alone_hint), color = ClinkColors.Amber, style = MaterialTheme.typography.bodyMedium)
            }
            CodeCard(code = session.code, onShare = { container.share(invite) })
            if (session.isHost) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Only games that have online rules (spec 2026-11-25 §8).
                    GameId.entries.filter { it.playsOnline }.forEach { game ->
                        WallChip(
                            text = game.title(),
                            icon = game.icon(),
                            selected = game == meta.game,
                            compact = true,
                            onClick = { scope.launch { session.setGame(game, decksFor(game, meta.decks, library.themes, pool)) } },
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (entitlements.canMix) {
                        WallChip(
                            text = "🔀 " + stringResource(Res.string.mix_decks),
                            selected = mixing,
                            compact = true,
                            onClick = {
                                // Leaving mix mode keeps the first deck chosen.
                                if (mixing && meta.decks.isMix) scope.launch { session.setGame(meta.game, listOf(meta.decks.first())) }
                                mixMode = !mixing
                            },
                        )
                    }
                    Level.entries.forEach { level ->
                        WallChip(
                            text = level.name,
                            selected = DeckChoice(level) in meta.decks,
                            color = level.color(),
                            compact = true,
                            onClick = { tap(DeckChoice(level)) },
                        )
                    }
                    // Only themes the host can already play: buying or gift-picking stays out of the room.
                    library.themes
                        .filter { it.availableIn(meta.game) && deckAccess(it.level, it, entitlements) == DeckAccess.Open }
                        .forEach { t ->
                            WallChip(
                                text = t.name.localized(),
                                selected = DeckChoice(t.level, t.id) in meta.decks,
                                color = t.level.color(),
                                compact = true,
                                onClick = { tap(DeckChoice(t.level, t.id)) },
                            )
                        }
                }
            } else {
                fun poolName(choice: DeckChoice) = pool.firstOrNull { it.deck.choice == choice }?.deck?.name
                // A mix names its decks: "MIX · HARD · Office".
                val label = if (meta.decks.isMix) {
                    (listOf("MIX") + meta.decks.map { d -> d.theme?.let { id -> library.themes.find { it.id == id }?.name?.localized() } ?: poolName(d) ?: d.level.name })
                        .joinToString(" · ")
                } else {
                    theme?.name?.localized() ?: poolName(meta.decks.first()) ?: meta.level.name
                }
                WallChip(text = label, selected = true, color = meta.level.color(), compact = true)
            }
            RoomDecks(session, pool, meta.game, meta.decks, snap.members, onPick = if (session.isHost) ::tap else null)
            Text(
                text = stringResource(Res.string.lobby_players, players.size, PlayerNames.MAX).toUpperCase(Locale.current),
                color = ClinkColors.Muted,
                style = MaterialTheme.typography.labelLarge,
            )
            if (session.isHost && meta.game == GameId.CUP_PONG && players.size > 2) {
                Text(stringResource(Res.string.lobby_pick_pair), color = ClinkColors.Amber, style = MaterialTheme.typography.bodyMedium)
            }
            players.forEach { member ->
                val picked = member.uid in livePair
                MemberRow(
                    member = member,
                    online = member.uid in present,
                    isHost = member.uid == meta.hostUid,
                    isMe = member.uid == session.me.uid,
                    picked = picked,
                    onPick = if (session.isHost && meta.game == GameId.CUP_PONG) {
                        { pair = if (picked) pair - member.uid else (livePair + member.uid).takeLast(2) }
                    } else {
                        null
                    },
                    onRemove = if (session.isHost && member.uid != session.me.uid) ({ removing = member }) else null,
                    onMenu = if (member.uid != session.me.uid) ({ onMenu(PlayerText(member.uid, member.name)) }) else null,
                )
            }
        }
        if (session.isHost) {
            if (startFailed || !canStart) {
                Text(
                    text = if (meta.game == GameId.CUP_PONG && ready > 2) {
                        stringResource(Res.string.lobby_pick_pair)
                    } else {
                        stringResource(Res.string.lobby_need_players, meta.game.minPlayers)
                    },
                    color = ClinkColors.Muted,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (container.night.titles(prefs.night).isNotEmpty()) {
                SecondaryButton(text = stringResource(Res.string.night_summary), onClick = onNight, modifier = Modifier.fillMaxWidth())
            }
            PrimaryButton(
                text = stringResource(Res.string.lobby_start),
                enabled = canStart && !starting,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    starting = true
                    scope.launch {
                        val chosen = if (meta.game == GameId.CUP_PONG && livePair.size == 2) livePair else null
                        startFailed = !session.startGame(chosen)
                        starting = false
                    }
                },
            )
        } else {
            WaitingLabel(stringResource(Res.string.lobby_waiting_start))
        }
    }

    removing?.let { member ->
        PosterDialog(
            title = stringResource(Res.string.lobby_remove_title, member.name),
            confirmText = stringResource(Res.string.lobby_remove_confirm),
            cancelText = stringResource(Res.string.cancel),
            onConfirm = { removing = null; scope.launch { session.removePlayer(member.uid) } },
            onDismiss = { removing = null },
            destructive = true,
        )
    }
    askAdult?.let { decks ->
        AdultConfirmDialog(
            onConfirm = { askAdult = null; scope.launch { session.setGame(meta.game, decks) } },
            onDismiss = { askAdult = null },
        )
    }
}

/**
 * The decks [game] plays after a game switch: those that fit it (spec 2026-12-23-deck-mix). A theme or [pool] deck that
 * doesn't fit is dropped; with nothing left, the strongest level's base deck.
 */
private fun decksFor(game: GameId, decks: List<DeckChoice>, themes: List<Theme>, pool: List<PoolDeck>): List<DeckChoice> =
    decks.filter { d ->
        d.theme == null || themes.any { it.id == d.theme && it.availableIn(game) } ||
            pool.any { it.deck.choice == d && it.deck.missingFor(game).isEmpty() }
    }
        .ifEmpty { listOf(DeckChoice(decks.displayLevel())) }

@Composable
internal fun CodeCard(code: String, onShare: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ClinkColors.WallRaised, RoundedCornerShape(16.dp))
            .border(2.dp, ClinkColors.Acid, RoundedCornerShape(16.dp))
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(stringResource(Res.string.lobby_code).toUpperCase(Locale.current), color = ClinkColors.Muted, style = MaterialTheme.typography.labelLarge)
        Text(
            text = code.toList().joinToString(" "),
            color = ClinkColors.Acid,
            style = MaterialTheme.typography.displaySmall.copy(fontFamily = ClinkFonts.spray, fontSize = 40.sp),
            textAlign = TextAlign.Center,
        )
        SecondaryButton(text = stringResource(Res.string.lobby_invite), onClick = onShare, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
internal fun MemberRow(
    member: Member,
    online: Boolean = true,
    isHost: Boolean,
    isMe: Boolean,
    picked: Boolean,
    onPick: (() -> Unit)?,
    onRemove: (() -> Unit)?,
    onMenu: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (picked) ClinkColors.Acid.copy(alpha = 0.18f) else ClinkColors.WallRaised)
            .border(2.dp, if (picked) ClinkColors.Acid else Color.Transparent, shape)
            .then(if (onPick != null) Modifier.clickable(role = Role.Checkbox, onClick = onPick) else Modifier)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box {
            AvatarBadge(avatarId = member.avatarId, name = member.name, size = 40.dp)
            // Presence dot: acid when present, grey when the phone dropped or its heartbeat went stale.
            Box(
                Modifier.align(Alignment.BottomEnd).size(12.dp)
                    .background(if (online || isMe) ClinkColors.Acid else ClinkColors.Muted, CircleShape)
                    .border(2.dp, ClinkColors.WallRaised, CircleShape),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(member.name, color = ClinkColors.Paper, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            if (isHost) Text(stringResource(Res.string.lobby_host_badge), color = ClinkColors.Amber, style = MaterialTheme.typography.labelMedium)
        }
        if (onMenu != null) CardButton(Res.drawable.ic_report, Res.string.report_or_block, onMenu, ClinkColors.Muted)
        if (onRemove != null) {
            Text(
                text = "×",
                modifier = Modifier.size(40.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onRemove).padding(top = 4.dp),
                color = ClinkColors.Muted,
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * True when the room shows a running game. A one-phone game (possible only from another app version) is never shown
 * as running: the room stays a lobby.
 */
internal fun isPlaying(meta: LobbyMeta?, session: SessionState?): Boolean =
    meta?.status == LobbyStatus.PLAYING && session != null && session.game.playsOnline
