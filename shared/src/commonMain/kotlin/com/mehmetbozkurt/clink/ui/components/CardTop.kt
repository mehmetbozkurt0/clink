package com.mehmetbozkurt.clink.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.mehmetbozkurt.clink.resources.Res
import com.mehmetbozkurt.clink.resources.cd_hide_card
import com.mehmetbozkurt.clink.resources.ic_hide
import com.mehmetbozkurt.clink.resources.ic_report
import com.mehmetbozkurt.clink.resources.report_card
import com.mehmetbozkurt.clink.ui.theme.ClinkColors
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** Reports the card on screen; set only in online games, for a card from a user's deck (spec 2026-12-23-custom-decks). */
val LocalReportCard = compositionLocalOf<(() -> Unit)?> { null }

/** The top line of a card: its [tags], then the report button ([LocalReportCard]) and the hide button, if there are any. */
@Composable
internal fun CardTop(onHide: (() -> Unit)?, tags: @Composable RowScope.() -> Unit) {
    val onReport = LocalReportCard.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tags()
        if (onReport != null || onHide != null) Spacer(Modifier.weight(1f))
        if (onReport != null) CardButton(Res.drawable.ic_report, Res.string.report_card, onReport)
        if (onHide != null) CardButton(Res.drawable.ic_hide, Res.string.cd_hide_card, onHide)
    }
}

@Composable
internal fun CardButton(icon: DrawableResource, label: StringResource, onClick: () -> Unit, tint: Color = ClinkColors.InkMuted) {
    Box(
        modifier = Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = stringResource(label),
            modifier = Modifier.size(24.dp),
            tint = tint,
        )
    }
}
