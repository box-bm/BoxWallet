package com.boxdev.boxwallet.ui.theme

import com.boxdev.boxwallet.domain.model.AccountColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

/** Every pair of colors the app puts together, in the six schemes it ships. */
class ContrastTest {

    private val themes = mapOf(
        "light" to (lightScheme to lightMoneyColors),
        "light medium" to (lightMediumContrastScheme to lightMediumContrastMoneyColors),
        "light high" to (lightHighContrastScheme to lightHighContrastMoneyColors),
        "dark" to (darkScheme to darkMoneyColors),
        "dark medium" to (darkMediumContrastScheme to darkMediumContrastMoneyColors),
        "dark high" to (darkHighContrastScheme to darkHighContrastMoneyColors),
    )

    private class Pair(val name: String, val foreground: Color, val background: Color)

    private fun assertAll(least: Float, pairs: (ColorScheme, MoneyColors) -> List<Pair>) {
        val low = themes.flatMap { (theme, colors) ->
            pairs(colors.first, colors.second).mapNotNull { pair ->
                contrast(pair.foreground, pair.background).takeIf { it < least }?.let { "$theme: ${pair.name} $it" }
            }
        }
        assertEquals(emptyList<String>(), low)
    }

    private fun ColorScheme.accents(money: MoneyColors) =
        mapOf("primary" to primary, "tertiary" to tertiary, "error" to error, "income" to money.income, "expense" to money.expense)

    private val ColorScheme.cards get() = mapOf("card" to surfaceContainer, "pane card" to surfaceContainerHigh)

    @Test
    fun `text reads on every surface`() = assertAll(TEXT_CONTRAST) { c, money ->
        val surfaces = c.cards + mapOf("surface" to c.surface, "low" to c.surfaceContainerLow, "highest" to c.surfaceContainerHighest)
        val texts = c.accents(money) + mapOf("onSurface" to c.onSurface, "onSurfaceVariant" to c.onSurfaceVariant)
        surfaces.flatMap { (on, surface) -> texts.map { (name, text) -> Pair("$name on $on", text, surface) } }
    }

    @Test
    fun `text reads on every filled container`() = assertAll(TEXT_CONTRAST) { c, money ->
        listOf(
            Pair("primary", c.onPrimary, c.primary),
            Pair("primaryContainer", c.onPrimaryContainer, c.primaryContainer),
            Pair("secondaryContainer", c.onSecondaryContainer, c.secondaryContainer),
            Pair("tertiaryContainer", c.onTertiaryContainer, c.tertiaryContainer),
            Pair("errorContainer", c.onErrorContainer, c.errorContainer),
            Pair("incomeContainer", money.onIncomeContainer, money.incomeContainer),
            Pair("expenseContainer", money.onExpenseContainer, money.expenseContainer),
        )
    }

    @Test
    fun `bars and slices stand off the card and the track`() = assertAll(GRAPHIC_CONTRAST) { c, money ->
        c.cards.flatMap { (on, card) ->
            c.accents(money).flatMap { (name, accent) ->
                listOf(
                    Pair("muted $name on $on", accent.mutedOn(card), card),
                    Pair("$name on the track of $on", accent, c.progressTrack(card)),
                )
            } + Pair("other slice on $on", c.outline, card) +
                Pair("secondary slice on $on", c.secondary, card) +
                Pair("neutral slice on $on", c.onSurfaceVariant, card)
        }
    }

    @Test
    fun `every category color stands off the card`() = assertAll(GRAPHIC_CONTRAST) { c, _ ->
        val colors = if (c.surface.luminance() < 0.5f) darkChartColors else lightChartColors
        assertEquals(AccountColor.entries.toSet() - AccountColor.DEFAULT, colors.keys)
        c.cards.flatMap { (on, card) -> colors.map { (color, rgb) -> Pair("$color on $on", Color(0xFF000000L or rgb), card) } }
    }

    @Test
    fun `income and expense show on the balance panel`() = assertAll(GRAPHIC_CONTRAST) { c, money ->
        listOf(Pair("income", money.incomeOn(c.primary), c.primary), Pair("expense", money.expenseOn(c.primary), c.primary))
    }

    @Test
    fun `contrast matches the WCAG extremes`() {
        assertEquals(21f, contrast(Color.Black, Color.White), 0.01f)
        assertEquals(1f, contrast(Color.White, Color.White), 0.01f)
    }
}
