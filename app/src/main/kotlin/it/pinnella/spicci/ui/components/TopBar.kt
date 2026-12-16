package it.pinnella.spicci.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import it.pinnella.spicci.R
import it.pinnella.spicci.ui.theme.Spacing

/**
 * The 64 dp top bar of the mockups: optional close (or back) button on the left, then the title.
 * Without [actions] the title is centred, with an empty 48 dp slot on the right; with actions
 * (Edit expense) or a back button (Monthly budget) the title starts after the left button, or 16 dp
 * from the edge when there is none (Home).
 */
@Composable
fun SpicciTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onClose: (() -> Unit)? = null,
    /** Shows the back arrow instead of the close button. */
    onBack: (() -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    val noLeftSlot = onBack == null && onClose == null && actions != null
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .padding(start = if (noLeftSlot) Spacing.s4 else Spacing.s2, end = Spacing.s2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!noLeftSlot) Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            if (onBack != null) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("back")) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_back),
                        contentDescription = stringResource(R.string.action_back),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else if (onClose != null) {
                IconButton(onClick = onClose, modifier = Modifier.testTag("close")) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.action_close),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = if (actions == null && onBack == null) TextAlign.Center else TextAlign.Start,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        if (actions == null) Box(Modifier.size(48.dp)) else actions()
    }
}
