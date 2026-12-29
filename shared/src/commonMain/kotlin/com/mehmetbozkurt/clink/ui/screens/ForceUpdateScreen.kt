package com.mehmetbozkurt.clink.ui.screens

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import com.mehmetbozkurt.clink.purchase.StoreFront
import com.mehmetbozkurt.clink.resources.Res
import com.mehmetbozkurt.clink.resources.update_required_body
import com.mehmetbozkurt.clink.resources.update_required_body_ios
import com.mehmetbozkurt.clink.resources.update_required_button
import com.mehmetbozkurt.clink.resources.update_required_title
import com.mehmetbozkurt.clink.ui.components.PrimaryButton
import com.mehmetbozkurt.clink.ui.theme.ClinkColors
import org.jetbrains.compose.resources.stringResource

/**
 * Shown instead of the whole app while this build is too old (spec 2026-12-10-forced-update). Opens the store's update
 * page once on its own; the button opens it again after the player backs out.
 */
@Composable
fun ForceUpdateScreen(storeFront: StoreFront, onUpdate: () -> Unit) {
    LaunchedEffect(Unit) { onUpdate() }
    ScreenColumn {
        Spacer(Modifier.weight(1f))
        ScreenTitle(stringResource(Res.string.update_required_title))
        Text(
            text = stringResource(
                when (storeFront) {
                    StoreFront.GOOGLE_PLAY -> Res.string.update_required_body
                    StoreFront.APP_STORE -> Res.string.update_required_body_ios
                },
            ),
            color = ClinkColors.Muted,
            style = MaterialTheme.typography.bodyLarge,
        )
        PrimaryButton(text = stringResource(Res.string.update_required_button), onClick = onUpdate, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.weight(1f))
    }
}
