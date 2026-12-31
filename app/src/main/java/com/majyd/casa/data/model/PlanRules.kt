package com.majyd.casa.data.model

import java.time.LocalDate

object PlanRules {
    const val NAME_LIMIT = 120
    const val ACTIVITY_NAME_LIMIT = 160
    const val PREPARATION_NAME_LIMIT = 160

    fun isValidEpochDay(epochDay: Long): Boolean =
        runCatching { LocalDate.ofEpochDay(epochDay).year in 1..9999 }.getOrDefault(false)

    fun isValidTime(minutes: Int?): Boolean = minutes == null || minutes in 0..1439

    fun isValidActivityTimes(start: Int?, end: Int?): Boolean =
        isValidTime(start) && isValidTime(end) && (end == null || (start != null && end > start))
}
