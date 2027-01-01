package com.boxdev.boxwallet.util

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DateFormatsTest {

    private val original = Locale.getDefault()
    private val day = LocalDate.of(2026, 12, 30)

    @Before
    fun spanish() = Locale.setDefault(Locale.forLanguageTag("es-GT"))

    @After
    fun restore() = Locale.setDefault(original)

    @Test
    fun `Spanish puts the day before the month`() {
        // The JVM's short Spanish months end in a period; Android's don't.
        assertEquals("30 dic", day.format(DateFormats.shortDay(withYear = false)).replace(".", ""))
        assertEquals("30 dic 2026", day.format(DateFormats.mediumDate).replace(".", ""))
        assertEquals("Miércoles, 30 de diciembre", DateFormats.dayLabel(day))
        assertEquals("Diciembre de 2026", DateFormats.monthLabel(YearMonth.of(2026, 12)))
    }

    @Test
    fun `English follows its own order after a language change`() {
        day.format(DateFormats.mediumDate)
        Locale.setDefault(Locale.US)
        assertEquals("Dec 30, 2026", day.format(DateFormats.mediumDate))
        assertEquals("Wednesday, December 30", DateFormats.dayLabel(day))
        assertEquals("December 2026", DateFormats.monthLabel(YearMonth.of(2026, 12)))
    }

    @Test
    fun `a range names both years only when it crosses one`() {
        Locale.setDefault(Locale.US)
        assertEquals("Dec 14 – Dec 20, 2026", DateFormats.rangeLabel(LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 20)))
        assertEquals("Dec 28, 2026 – Jan 3, 2027", DateFormats.rangeLabel(LocalDate.of(2026, 12, 28), LocalDate.of(2027, 1, 3)))
    }
}
