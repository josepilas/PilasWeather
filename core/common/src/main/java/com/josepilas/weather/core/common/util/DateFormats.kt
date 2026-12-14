package com.josepilas.weather.core.common.util

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * Locale-aware formatting helpers. Dates and numbers are formatted with
 * java.time / Android locale APIs — never hardcoded in language packs.
 */
object DateFormats {

    fun time(time: LocalDateTime, locale: Locale, zone: ZoneId): String =
        time.atZone(zone)
            .withZoneSameInstant(zone)
            .format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale))

    fun hourShort(time: LocalDateTime, locale: Locale): String =
        time.format(DateTimeFormatter.ofPattern("HH", locale))

    fun weekday(date: LocalDate, locale: Locale): String =
        date.format(DateTimeFormatter.ofPattern("EEEE", locale))

    fun weekdayShort(date: LocalDate, locale: Locale): String =
        date.format(DateTimeFormatter.ofPattern("EEE", locale))

    fun dateMedium(date: LocalDate, locale: Locale): String =
        date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))

    fun dateTime(instant: Instant, zone: ZoneId, locale: Locale): String =
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
            .withLocale(locale)
            .format(instant.atZone(zone))

    fun isoDate(date: LocalDate): String = date.toString() // yyyy-MM-dd

    fun parseIsoDate(text: String): LocalDate? = runCatching { LocalDate.parse(text) }.getOrNull()
}

/** Number formatting: respects locale decimal separators. */
object NumberFormats {
    fun temperature(value: Double, locale: Locale, decimals: Int = 0): String =
        String.format(locale, "%.${decimals}f", value)

    fun percent(value: Int, locale: Locale): String =
        String.format(locale, "%d", value)

    fun oneDecimal(value: Double, locale: Locale): String =
        String.format(locale, "%.1f", value)
}

/**
 * Sun position helpers for day/night icon selection across arbitrary longitudes.
 */
object SunEvents {
    /**
     * Cheap solar noon estimate used only for isDay when a provider omits it.
     * Accurate sunrise/sunset come from the provider; this is a fallback that
     * assumes 6h/18h local solar time rather than inventing precision.
     */
    fun isDayAt(localDateTime: LocalDateTime): Boolean {
        val hour = localDateTime.hour
        return hour in 6..17
    }
}
