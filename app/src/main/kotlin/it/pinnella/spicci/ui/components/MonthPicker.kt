package it.pinnella.spicci.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import it.pinnella.spicci.R
import it.pinnella.spicci.domain.calc.MonthPickerRange
import java.time.Month
import java.time.YearMonth

/** Test tags, also resource ids for Maestro. */
object MonthPickerTags {
    const val DIALOG = "month_picker"
    const val YEAR = "month_picker_year"
    const val PREVIOUS_YEAR = "month_picker_previous_year"
    const val NEXT_YEAR = "month_picker_next_year"
    const val CURRENT = "month_picker_current"
    const val CANCEL = "month_picker_cancel"
    fun month(month: YearMonth) = "month_picker_$month"
}

/** F22: the month shown, the range the picker offers and what to do with the chosen month. */
class MonthPicking(val month: YearMonth, val range: MonthPickerRange, val onPick: (YearMonth) -> Unit)

/**
 * The title of the month between the arrows (Home, Categorie, Andamento). With [picking] a tap opens the month
 * picker (a small arrow under the title says so); without, it is plain text as before.
 */
@Composable
fun MonthTitle(title: String, style: TextStyle, tag: String, picking: MonthPicking?, modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    val tint = MaterialTheme.colorScheme.onSurfaceVariant
    val openPicker = { open = true }
    val label = stringResource(R.string.month_picker_open)
    Row(
        modifier = modifier.heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        // The title fades from one month to the next, with the content below sliding.
        Crossfade(targetState = title, animationSpec = tween(MONTH_TRANSITION_MS), modifier = Modifier.weight(1f, fill = false), label = "title") { shown ->
            Text(
                text = shown,
                style = style,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                // The text itself is the button: one node with the tag and the title, for tests, Maestro and TalkBack.
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .then(if (picking != null) Modifier.clickable(role = Role.Button, onClickLabel = label, onClick = openPicker) else Modifier)
                    .padding(horizontal = 8.dp, vertical = 12.dp)
                    .testTag(tag)
                    .semantics {
                        heading()
                        // Read aloud when the arrows change the month.
                        liveRegion = LiveRegionMode.Polite
                    },
            )
        }
        if (picking != null) {
            // The small arrow says the title opens something; it opens the picker too, without a node of its own.
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = tint,
                modifier = Modifier
                    .size(18.dp)
                    .rotate(90f)
                    .clearAndSetSemantics { }
                    .pointerInput(Unit) { detectTapGestures { openPicker() } },
            )
        }
    }
    if (open && picking != null) {
        MonthPickerDialog(
            selected = picking.month,
            range = picking.range,
            onPick = { open = false; picking.onPick(it) },
            onDismiss = { open = false },
        )
    }
}

/** F22: the year with its arrows, then the twelve months in a 3×4 grid; months after the current one are off. */
@Composable
fun MonthPickerDialog(selected: YearMonth, range: MonthPickerRange, onPick: (YearMonth) -> Unit, onDismiss: () -> Unit) {
    var year by rememberSaveable { mutableIntStateOf(selected.year.coerceIn(range.years)) }
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        // Dialogs are windows of their own: Maestro needs the test tags as resource ids here too.
        modifier = Modifier
            .semantics { testTagsAsResourceId = true }
            .testTag(MonthPickerTags.DIALOG),
        title = { Text(stringResource(R.string.month_picker_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    val canGoBack = year > range.years.first
                    val canGoOn = year < range.years.last
                    IconButton(onClick = { year-- }, enabled = canGoBack, modifier = Modifier.testTag(MonthPickerTags.PREVIOUS_YEAR)) {
                        Icon(
                            painterResource(R.drawable.ic_chevron_left),
                            stringResource(R.string.month_picker_previous_year),
                            tint = if (canGoBack) colors.onSurfaceVariant else colors.onSurfaceVariant.copy(alpha = 0.38f),
                        )
                    }
                    Text(
                        text = year.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .weight(1f)
                            .semantics { liveRegion = LiveRegionMode.Polite }
                            .testTag(MonthPickerTags.YEAR),
                    )
                    IconButton(onClick = { year++ }, enabled = canGoOn, modifier = Modifier.testTag(MonthPickerTags.NEXT_YEAR)) {
                        Icon(
                            painterResource(R.drawable.ic_chevron_right),
                            stringResource(R.string.month_picker_next_year),
                            tint = if (canGoOn) colors.onSurfaceVariant else colors.onSurfaceVariant.copy(alpha = 0.38f),
                        )
                    }
                }
                Month.entries.chunked(3).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { m ->
                            val month = YearMonth.of(year, m)
                            MonthCell(
                                month = month,
                                isSelected = month == selected,
                                isCurrent = month == range.current,
                                enabled = range.canPick(month),
                                onClick = { onPick(month) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onPick(range.current) }, modifier = Modifier.testTag(MonthPickerTags.CURRENT)) {
                Text(stringResource(R.string.month_picker_current))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag(MonthPickerTags.CANCEL)) {
                Text(stringResource(R.string.month_picker_cancel))
            }
        },
    )
}

@Composable
private fun MonthCell(month: YearMonth, isSelected: Boolean, isCurrent: Boolean, enabled: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val name = formatMonthInSentence(month)
    val description = when {
        isCurrent -> stringResource(R.string.month_picker_cell_current, name)
        else -> name
    }
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(if (isSelected) colors.primary else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = description
                selected = isSelected
            }
            .testTag(MonthPickerTags.month(month)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = formatMonthShort(month),
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = if (isSelected || isCurrent) FontWeight.Bold else FontWeight.Normal,
            ),
            color = when {
                isSelected -> colors.onPrimary
                !enabled -> colors.onSurface.copy(alpha = 0.38f)
                isCurrent -> colors.primary
                else -> colors.onSurface
            },
        )
    }
}
