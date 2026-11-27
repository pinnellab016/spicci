package it.pinnella.spicci.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import it.pinnella.spicci.ui.theme.spicciColors

/**
 * Category colour as a filled circle with the icon on top ([iconOverride] replaces it, for example
 * with a check mark when selected). Decorative: the name is always shown nearby.
 */
@Composable
fun CategoryBadge(
    colorIndex: Int,
    iconKey: String,
    size: Dp,
    iconSize: Dp,
    modifier: Modifier = Modifier,
    @DrawableRes iconOverride: Int? = null,
) {
    Box(
        modifier = modifier
            .size(size)
            .background(categoryColor(colorIndex), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(iconOverride ?: CategoryIcon.drawableFor(iconKey)),
            contentDescription = null,
            tint = MaterialTheme.spicciColors.onCategory,
            modifier = Modifier.size(iconSize),
        )
    }
}

/** One of the ten category colours; an out-of-range index (never expected) falls back to the first. */
@Composable
fun categoryColor(colorIndex: Int): Color {
    val colors = MaterialTheme.spicciColors.categories
    return colors.getOrElse(colorIndex) { colors.first() }
}
