package com.example.util

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

val DAYS_OF_WEEK = listOf(
    "Sunday",
    "Monday",
    "Tuesday",
    "Wednesday",
    "Thursday",
    "Friday",
    "Saturday",
)

fun todayDateKey(): String = LocalDate.now().toString()

fun tomorrowDateKey(): String = LocalDate.now().plusDays(1).toString()

/**
 * Maps java.time DayOfWeek to MewTime's 0=Sunday .. 6=Saturday convention.
 */
fun DayOfWeek.toMewIndex(): Int = when (this) {
    DayOfWeek.SUNDAY -> 0
    DayOfWeek.MONDAY -> 1
    DayOfWeek.TUESDAY -> 2
    DayOfWeek.WEDNESDAY -> 3
    DayOfWeek.THURSDAY -> 4
    DayOfWeek.FRIDAY -> 5
    DayOfWeek.SATURDAY -> 6
}

fun dayOfWeekOf(dateKey: String): Int {
    return runCatching {
        LocalDate.parse(dateKey).dayOfWeek.toMewIndex()
    }.getOrDefault(LocalDate.now().dayOfWeek.toMewIndex())
}

fun formatTime12h(hhmm: String): String {
    val parts = hhmm.split(":")
    if (parts.size != 2) return hhmm
    val h = parts[0].toIntOrNull() ?: return hhmm
    val m = parts[1].toIntOrNull() ?: return hhmm
    val h12 = ((h + 11) % 12) + 1
    val amPm = if (h < 12) "AM" else "PM"
    return String.format(Locale.US, "%d:%02d %s", h12, m, amPm)
}

fun formatFullDate(dateKey: String): String {
    return runCatching {
        val date = LocalDate.parse(dateKey)
        date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH))
    }.getOrDefault(dateKey)
}

fun formatMonthYear(yearMonth: YearMonth): String {
    return yearMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH))
}
