package com.boxdev.boxwallet.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HideOnScrollTest {

    private val button = HideOnScroll(thresholdPx = 24f)

    private fun scroll(consumed: Float, available: Float = 0f) {
        button.onPostScroll(Offset(0f, consumed), Offset(0f, available), NestedScrollSource.UserInput)
    }

    @Test
    fun `hides going down and returns going up`() {
        scroll(-30f)
        assertFalse(button.visible)
        scroll(30f)
        assertTrue(button.visible)
    }

    @Test
    fun `small moves add up in one direction only`() {
        scroll(-20f)
        scroll(5f)
        scroll(-20f)
        assertTrue(button.visible)
        scroll(-5f)
        assertFalse(button.visible)
    }

    @Test
    fun `pulling down a list that no longer scrolls brings it back`() {
        scroll(-30f)
        scroll(consumed = 0f, available = 30f)
        assertTrue(button.visible)
    }

    @Test
    fun `pushing past the end or sideways does not hide it`() {
        scroll(consumed = 0f, available = -80f)
        button.onPostScroll(Offset(-80f, 0f), Offset.Zero, NestedScrollSource.UserInput)
        assertTrue(button.visible)
    }
}
