package com.boxdev.boxwallet.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

/** The least contrast of text with its background (WCAG AA). */
const val TEXT_CONTRAST = 4.5f

/** The least contrast of a graphic that carries meaning, such as a bar or a slice, with what surrounds it. */
const val GRAPHIC_CONTRAST = 3f

/** WCAG contrast between two opaque colors, from 1 to 21. */
fun contrast(a: Color, b: Color): Float {
    val x = a.luminance()
    val y = b.luminance()
    return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f)
}

/**
 * How far this color can be mixed toward [background] to look quieter and still be seen on it: up to 45%, less
 * when [GRAPHIC_CONTRAST] asks for it. Measured instead of fixed, so it also holds for wallpaper colors.
 */
fun Color.quietestMix(background: Color): Float =
    (9 downTo 0).map { it * 0.05f }.first { it == 0f || contrast(lerp(this, background, it), background) >= GRAPHIC_CONTRAST }

/** A de-emphasized version of this color that still stands off [background]. */
fun Color.mutedOn(background: Color): Color = lerp(this, background, quietestMix(background))

/** The unfilled part of a progress bar on [card]: visible, but well behind the fill. */
fun ColorScheme.progressTrack(card: Color): Color = lerp(card, outlineVariant, 0.35f)

/** The first of [candidates] that can be seen on [background], or the most visible one. */
fun visibleOn(background: Color, candidates: List<Color>): Color =
    candidates.firstOrNull { contrast(it, background) >= GRAPHIC_CONTRAST } ?: candidates.maxBy { contrast(it, background) }

/** Income and expense marks on a [ColorScheme.primary] panel, where the high contrast containers would sink in. */
fun MoneyColors.incomeOn(primary: Color): Color =
    visibleOn(primary, listOf(incomeContainer, lightMoneyColors.incomeContainer, lightMoneyColors.income))

fun MoneyColors.expenseOn(primary: Color): Color =
    visibleOn(primary, listOf(expenseContainer, lightMoneyColors.expenseContainer, lightMoneyColors.expense))
