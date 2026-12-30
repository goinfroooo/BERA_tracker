package com.irox.bera.data

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object DaySelector {
    private val paris: ZoneId = ZoneId.of("Europe/Paris")
    private val isoDate: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    fun nowParis(): LocalDateTime = LocalDateTime.now(paris)

    fun targetDay(now: LocalDateTime = nowParis()): TargetDay {
        return if (now.hour >= 17) TargetDay.TOMORROW else TargetDay.TODAY
    }

    fun targetDate(now: LocalDateTime = nowParis()): LocalDate {
        val today = now.toLocalDate()
        return if (targetDay(now) == TargetDay.TOMORROW) today.plusDays(1) else today
    }

    fun format(date: LocalDate): String = date.format(isoDate)

    fun frenchLabel(date: LocalDate): String {
        val formatter = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", java.util.Locale.FRENCH)
        return date.format(formatter).replaceFirstChar { it.titlecase(java.util.Locale.FRENCH) }
    }
}
