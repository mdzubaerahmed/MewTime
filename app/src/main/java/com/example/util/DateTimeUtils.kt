package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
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

private val MONTH_NAMES = listOf(
    "January",
    "February",
    "March",
    "April",
    "May",
    "June",
    "July",
    "August",
    "September",
    "October",
    "November",
    "December",
)

data class MewYearMonth(
    val year: Int,
    val monthValue: Int, // 1..12
) {
    fun plusMonths(delta: Long): MewYearMonth {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthValue - 1)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, delta.toInt())
        }
        return MewYearMonth(
            year = cal.get(Calendar.YEAR),
            monthValue = cal.get(Calendar.MONTH) + 1,
        )
    }

    fun firstDayOfWeekIndex(): Int {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthValue - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY // 0 = Sunday .. 6 = Saturday
    }

    fun lengthOfMonth(): Int {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthValue - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    companion object {
        fun now(): MewYearMonth {
            val cal = Calendar.getInstance()
            return MewYearMonth(
                year = cal.get(Calendar.YEAR),
                monthValue = cal.get(Calendar.MONTH) + 1,
            )
        }
    }
}

private fun Calendar.toDateKey(): String {
    return String.format(
        Locale.US,
        "%04d-%02d-%02d",
        get(Calendar.YEAR),
        get(Calendar.MONTH) + 1,
        get(Calendar.DAY_OF_MONTH),
    )
}

fun parseDateTriple(dateKey: String): Triple<Int, Int, Int>? {
    val parts = dateKey.trim().split("-")
    if (parts.size != 3) return null
    val y = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    val d = parts[2].toIntOrNull() ?: return null
    if (m !in 1..12 || d !in 1..31) return null
    return Triple(y, m, d)
}

fun todayYearMonthDay(): Triple<Int, Int, Int> {
    val cal = Calendar.getInstance()
    return Triple(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
}

fun todayDateKey(): String = Calendar.getInstance().toDateKey()

fun tomorrowDateKey(): String = Calendar.getInstance().apply {
    add(Calendar.DAY_OF_YEAR, 1)
}.toDateKey()

fun currentTimeMinutes(): Int {
    val cal = Calendar.getInstance()
    return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
}

fun dayOfWeekOf(dateKey: String): Int {
    val triple = parseDateTriple(dateKey)
    val cal = Calendar.getInstance()
    if (triple != null) {
        cal.set(Calendar.YEAR, triple.first)
        cal.set(Calendar.MONTH, triple.second - 1)
        cal.set(Calendar.DAY_OF_MONTH, triple.third)
    }
    return (cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY).coerceIn(0, 6)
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
    val triple = parseDateTriple(dateKey) ?: return dateKey
    return runCatching {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, triple.first)
            set(Calendar.MONTH, triple.second - 1)
            set(Calendar.DAY_OF_MONTH, triple.third)
        }
        SimpleDateFormat("EEEE, d MMMM yyyy", Locale.ENGLISH).format(cal.time)
    }.getOrDefault(dateKey)
}

fun formatMonthYear(yearMonth: MewYearMonth): String {
    val name = MONTH_NAMES.getOrElse(yearMonth.monthValue - 1) { "" }
    return "$name ${yearMonth.year}".trim()
}
