package com.majyd.casa.data.model

import java.time.LocalDate

object TripDateRules {
    fun isValidEpochDay(value: Long?): Boolean = value == null || runCatching { LocalDate.ofEpochDay(value) }.isSuccess

    fun isValidInterval(start: Long?, end: Long?): Boolean =
        isValidEpochDay(start) && isValidEpochDay(end) && (start == null || end == null || end >= start)

    fun isWithinTrip(tripStart: Long?, tripEnd: Long?, date: Long?): Boolean {
        if (date == null) return true
        if (!isValidInterval(tripStart, tripEnd) || !isValidEpochDay(date)) return false
        return (tripStart == null || date >= tripStart) && (tripEnd == null || date <= tripEnd)
    }

    fun dayCount(start: Long?, end: Long?): Long? = if (!isValidInterval(start, end) || start == null || end == null) null else {
        val difference = end - start
        difference.takeIf { it >= 0L }?.plus(1L)
    }
}
