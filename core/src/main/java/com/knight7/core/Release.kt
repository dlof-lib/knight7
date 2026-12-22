package com.knight7.core

import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

fun formatRelease(millis: Long): String =
    DateTimeFormatter.ofPattern("EEEE d MMMM yyyy · HH:mm", Locale("ar"))
        .format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))

/** نفس يوم الشهر والساعة في أول شهر قادم (أو آخر يوم إن كان الشهر أقصر). */
fun nextMonthly(previous: Long, day: Int, now: Long = System.currentTimeMillis()): Long {
    val base: ZonedDateTime = Instant.ofEpochMilli(previous).atZone(ZoneId.systemDefault())
    var months = 1L
    while (true) {
        val month = base.withDayOfMonth(1).plusMonths(months)
        val date = month.withDayOfMonth(minOf(day, month.toLocalDate().lengthOfMonth()))
        val millis = date.toInstant().toEpochMilli()
        if (millis > now) return millis
        months++
    }
}
