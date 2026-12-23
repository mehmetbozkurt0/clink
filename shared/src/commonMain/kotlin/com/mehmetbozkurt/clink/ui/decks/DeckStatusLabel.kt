package com.mehmetbozkurt.clink.ui.decks

import androidx.compose.runtime.Composable
import com.mehmetbozkurt.clink.content.DeckStatus
import com.mehmetbozkurt.clink.resources.Res
import com.mehmetbozkurt.clink.resources.deck_status_approved
import com.mehmetbozkurt.clink.resources.deck_status_pending
import com.mehmetbozkurt.clink.resources.deck_status_private
import com.mehmetbozkurt.clink.resources.deck_status_rejected
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun DeckStatus.label(): String = stringResource(
    when (this) {
        DeckStatus.PRIVATE -> Res.string.deck_status_private
        DeckStatus.PENDING -> Res.string.deck_status_pending
        DeckStatus.APPROVED -> Res.string.deck_status_approved
        DeckStatus.REJECTED -> Res.string.deck_status_rejected
    },
)
