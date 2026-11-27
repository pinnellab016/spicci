package it.pinnella.spicci.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.pinnella.spicci.R
import it.pinnella.spicci.domain.money.KeypadKey
import it.pinnella.spicci.ui.theme.Radius
import it.pinnella.spicci.ui.theme.Spacing

private val KeypadRows: List<List<KeypadKey>> = listOf(
    listOf(KeypadKey.Digit(1), KeypadKey.Digit(2), KeypadKey.Digit(3)),
    listOf(KeypadKey.Digit(4), KeypadKey.Digit(5), KeypadKey.Digit(6)),
    listOf(KeypadKey.Digit(7), KeypadKey.Digit(8), KeypadKey.Digit(9)),
    listOf(KeypadKey.Comma, KeypadKey.Digit(0), KeypadKey.Backspace),
)

/** Test tag of a key, also the resource id Maestro sees: "key_7", "key_comma", "key_backspace". */
fun keypadTag(key: KeypadKey): String = when (key) {
    is KeypadKey.Digit -> "key_${key.value}"
    KeypadKey.Comma -> "key_comma"
    KeypadKey.Backspace -> "key_backspace"
}

/** The app keypad for amounts: digits, comma and backspace, as in nuova-spesa-a.html. */
@Composable
fun AmountKeypad(onKey: (KeypadKey) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Spacing.s2)) {
        KeypadRows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s2)) {
                row.forEach { key ->
                    KeypadButton(key = key, onClick = { onKey(key) }, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun KeypadButton(key: KeypadKey, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val label = when (key) {
        is KeypadKey.Digit -> key.value.toString()
        KeypadKey.Comma -> stringResource(R.string.keypad_comma)
        KeypadKey.Backspace -> stringResource(R.string.keypad_backspace)
    }
    Box(
        modifier = modifier
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(Radius.md))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .testTag(keypadTag(key))
            .clickable(onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
                onClick { onClick(); true }
            },
        contentAlignment = Alignment.Center,
    ) {
        when (key) {
            is KeypadKey.Digit -> KeyText(key.value.toString())
            KeypadKey.Comma -> KeyText(",")
            KeypadKey.Backspace -> Icon(
                painter = painterResource(R.drawable.ic_backspace),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun KeyText(text: String) {
    Text(text = text, fontSize = 24.sp, color = MaterialTheme.colorScheme.onSurface)
}
