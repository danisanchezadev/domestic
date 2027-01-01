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

    fun areValidCoordinates(latitude: Double?, longitude: Double?): Boolean = when {
        latitude == null && longitude == null -> true
        latitude == null || longitude == null -> false
        !latitude.isFinite() || !longitude.isFinite() -> false
        else -> latitude in -90.0..90.0 && longitude in -180.0..180.0
    }

    fun hasCoherentLocation(location: String, latitude: Double?, longitude: Double?): Boolean =
        areValidCoordinates(latitude, longitude) && (latitude == null || location.isNotBlank())
}
