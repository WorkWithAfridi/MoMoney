package com.workwithafridi.momoney.core.ui

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Date/time presentation helpers (Android-only; money formatting lives in shared MoneyFormat). */
object DateFormats {
    private val zone: ZoneId get() = ZoneId.systemDefault()
    private val time = DateTimeFormatter.ofPattern("HH:mm", Locale.US)
    private val timeSeconds = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.US)
    private val dayMonth = DateTimeFormatter.ofPattern("MMM d", Locale.US)
    private val fullDate = DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.US)
    private val fullDateYear = DateTimeFormatter.ofPattern("EEEE, MMM d, yyyy", Locale.US)
    private val receipt = DateTimeFormatter.ofPattern("MMM d, yyyy · HH:mm:ss", Locale.US)
    private val monthYear = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US)

    fun localDate(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
    fun time(millis: Long): String = time.format(Instant.ofEpochMilli(millis).atZone(zone))
    fun timeWithSeconds(millis: Long): String = timeSeconds.format(Instant.ofEpochMilli(millis).atZone(zone))
    fun receipt(millis: Long): String = receipt.format(Instant.ofEpochMilli(millis).atZone(zone))
    fun monthYear(millis: Long): String = monthYear.format(Instant.ofEpochMilli(millis).atZone(zone))

    /** Chart axis label appropriate to the candle interval. */
    fun chartAxis(millis: Long, intervalMillis: Long): String {
        val zoned = Instant.ofEpochMilli(millis).atZone(zone)
        return if (intervalMillis >= 3_600_000L && zoned.hour == 0) dayMonth.format(zoned) else time.format(zoned)
    }

    fun dayHeader(date: LocalDate, today: LocalDate): String = when (date) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> if (date.year == today.year) fullDate.format(date) else fullDateYear.format(date)
    }

    /** "just now", "12s ago", "3m ago", "2h ago". */
    fun age(ageMillis: Long): String {
        val s = ageMillis / 1000
        return when {
            s < 2 -> "just now"
            s < 60 -> "${s}s ago"
            s < 3600 -> "${s / 60}m ago"
            else -> "${s / 3600}h ago"
        }
    }
}

/** "1 trade", "2 trades". English-only, like the rest of the app's copy. */
fun countOf(count: Int, singular: String, plural: String = "${singular}s"): String =
    "$count ${if (count == 1) singular else plural}"
