package com.boxdev.boxwallet.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource

/**
 * Hides a floating button while the content under it scrolls down and brings it back on the way up, so it
 * never stays on top of an amount. Put it on the content with `Modifier.nestedScroll`.
 */
class HideOnScroll(private val thresholdPx: Float = 24f) : NestedScrollConnection {
    var visible by mutableStateOf(true)
        private set

    /** Distance in the current direction; small jitters don't toggle the button. */
    private var travelled = 0f

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        // What is left over at the top also shows it: a list that got too short to scroll can still bring it back.
        val delta = if (consumed.y != 0f) consumed.y else available.y.coerceAtLeast(0f)
        if (delta == 0f) return Offset.Zero
        travelled = if ((delta > 0) == (travelled > 0)) travelled + delta else delta
        if (travelled <= -thresholdPx) visible = false
        if (travelled >= thresholdPx) visible = true
        return Offset.Zero
    }
}

/** A [HideOnScroll] that starts visible again for each [key]. */
@Composable
fun rememberHideOnScroll(key: Any? = Unit): HideOnScroll = remember(key) { HideOnScroll() }
