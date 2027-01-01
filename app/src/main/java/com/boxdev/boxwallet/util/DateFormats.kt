package com.boxdev.boxwallet.util

import android.text.format.DateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Every date and time the app shows. Screens never build their own formatter: a fixed pattern keeps the order of
 * one language ("dic 30"), and two patterns make two screens disagree. `DesignRulesTest` enforces it.
 *
 * Formatters are built once per locale, not per row or recomposition, and keyed by it, so a language change picks
 * up new ones.
 */
object DateFormats {
    private val cache = ConcurrentHashMap<Pair<Locale, String>, DateTimeFormatter>()

    private fun cached(key: String, locale: Locale = Locale.getDefault(), build: (Locale) -> DateTimeFormatter): DateTimeFormatter =
        cache.getOrPut(locale to key) { build(locale) }

    /** [skeleton]'s fields in the locale's own order. */
    private fun ofSkeleton(skeleton: String, locale: Locale = Locale.getDefault()): DateTimeFormatter =
        cached(skeleton, locale) { DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(it, skeleton), it) }

    /** "Nov 6, 2026" / "6 nov 2026". */
    val mediumDate: DateTimeFormatter get() = shortDay(withYear = true)

    /** "Nov 6" / "6 nov", with the year when [withYear]. */
    fun shortDay(withYear: Boolean, locale: Locale = Locale.getDefault()): DateTimeFormatter =
        ofSkeleton(if (withYear) "yMMMd" else "MMMd", locale)

    /** "3:45 PM" style time. */
    val shortTime: DateTimeFormatter
        get() = cached("shortTime") { DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(it) }

    /** "Wednesday, December 30" / "Miércoles, 30 de diciembre", with the year when [withYear]; for a heading. */
    fun dayLabel(day: LocalDate, withYear: Boolean = false): String =
        day.format(ofSkeleton(if (withYear) "yMMMMEEEEd" else "MMMMEEEEd")).capitalized()

    /** "December 2026" / "Diciembre de 2026"; for a heading or a switcher. */
    fun monthLabel(month: YearMonth): String = month.format(ofSkeleton("yMMMM")).capitalized()

    /** "Dec 28 – Jan 3, 2027" / "28 dic – 3 ene 2027". */
    fun rangeLabel(start: LocalDate, end: LocalDate): String =
        start.format(shortDay(withYear = start.year != end.year)) + " – " + end.format(mediumDate)

    /** A moment in the device's time zone: "Dec 30, 2026 · 9:41 AM". */
    fun moment(epochMillis: Long): String =
        LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMillis), ZoneId.systemDefault())
            .let { it.format(mediumDate) + " · " + it.format(shortTime) }

    private fun String.capitalized(): String = replaceFirstChar { it.titlecase() }
}
