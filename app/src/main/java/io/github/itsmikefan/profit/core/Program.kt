package io.github.itsmikefan.profit.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.ceil

/** Pure program maths, kept free of Android so it is unit-tested. */
object Program {
    /** The "gym day": before [dayStartHour] (default 04:00) still counts as the previous date. */
    fun gymDate(now: LocalDateTime, dayStartHour: Int = 4): LocalDate =
        if (now.hour < dayStartHour) now.toLocalDate().minusDays(1) else now.toLocalDate()

    /** 1-based program week for [today], clamped to the plan length. */
    fun weekNumber(start: LocalDate, today: LocalDate, weeks: Int): Int =
        (Math.floorDiv(ChronoUnit.DAYS.between(start, today), 7L) + 1).toInt().coerceIn(1, weeks)

    /** Monday of the week containing [date]; new plans start there so week 1 lines up with Mon–Sun. */
    fun weekStart(date: LocalDate): LocalDate = date.with(DayOfWeek.MONDAY)

    /** The first scheduled day on or after [today] (within a week) and its date. */
    fun <T> nextScheduled(days: List<T>, today: LocalDate, weekday: (T) -> Int): Pair<T, LocalDate>? =
        (0L..6L).firstNotNullOfOrNull { offset ->
            val date = today.plusDays(offset)
            days.firstOrNull { weekday(it) == date.dayOfWeek.value }?.let { it to date }
        }

    /** Deload weeks show half the sets, rounded up. */
    fun setsForWeek(sets: Int, setFactor: Double): Int = ceil(sets * setFactor).toInt().coerceAtLeast(1)
}
