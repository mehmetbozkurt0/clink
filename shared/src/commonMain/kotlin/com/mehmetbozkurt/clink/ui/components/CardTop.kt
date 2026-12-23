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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.mehmetbozkurt.clink.resources.Res
import com.mehmetbozkurt.clink.resources.cd_hide_card
import com.mehmetbozkurt.clink.resources.ic_hide
import com.mehmetbozkurt.clink.ui.theme.ClinkColors
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** The top line of a card: its [tags], and the hide button on the right unless [onHide] is null. */
@Composable
internal fun CardTop(onHide: (() -> Unit)?, tags: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tags()
        if (onHide != null) {
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onHide),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(Res.drawable.ic_hide),
                    contentDescription = stringResource(Res.string.cd_hide_card),
                    modifier = Modifier.size(24.dp),
                    tint = ClinkColors.InkMuted,
                )
            }
        }
    }
}
