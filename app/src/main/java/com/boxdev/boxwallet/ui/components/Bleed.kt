package com.boxdev.boxwallet.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainWidth

/**
 * Lets a horizontal row run over the page margin, so its items scroll to the edge of the screen instead of being
 * cut at the margin. Give the row the same [margin] as horizontal content padding: at rest its first item still
 * lines up with the page.
 */
fun Modifier.bleed(margin: Dp): Modifier = layout { measurable, constraints ->
    val extra = margin.roundToPx() * 2
    val placeable = measurable.measure(
        constraints.copy(minWidth = constraints.minWidth + extra, maxWidth = constraints.maxWidth + extra)
    )
    layout(constraints.constrainWidth(placeable.width - extra), placeable.height) { placeable.place(-extra / 2, 0) }
}
