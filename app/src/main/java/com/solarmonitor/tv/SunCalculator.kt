package com.solarmonitor.tv

import java.util.Calendar
import kotlin.math.*

/**
 * Calculates sunrise, sunset, and sun position based on location and date.
 * Uses simplified solar position algorithm suitable for display purposes.
 */
object SunCalculator {

    data class SunTimes(
        val sunrise: Double,  // Hours (e.g., 6.5 = 6:30)
        val sunset: Double,   // Hours (e.g., 20.5 = 20:30)
        val solarNoon: Double // Hours
    )

    data class SunPosition(
        val times: SunTimes,
        val currentHour: Double,
        val progress: Double,  // 0.0 = sunrise, 0.5 = noon, 1.0 = sunset
        val isDaytime: Boolean
    )

    /**
     * Calculate sunrise and sunset times for a given date and location.
     * @param dayOfYear Day of year (1-365)
     * @param latitude Latitude in degrees (positive = north)
     * @param longitude Longitude in degrees (positive = east)
     * @return SunTimes with sunrise, sunset, and solar noon in hours
     */
    fun calculateSunTimes(dayOfYear: Int, latitude: Double, longitude: Double): SunTimes {
        // Solar declination angle (simplified equation)
        val declination = 23.45 * sin(Math.toRadians(360.0 / 365.0 * (dayOfYear - 81)))
        val declinationRad = Math.toRadians(declination)
        val latitudeRad = Math.toRadians(latitude)

        // Hour angle at sunrise/sunset
        val cosHourAngle = -tan(latitudeRad) * tan(declinationRad)

        // Handle polar day/night
        val hourAngle = when {
            cosHourAngle < -1 -> 180.0  // Polar day (sun never sets)
            cosHourAngle > 1 -> 0.0     // Polar night (sun never rises)
            else -> Math.toDegrees(acos(cosHourAngle))
        }

        // Convert hour angle to hours
        val daylightHours = 2 * hourAngle / 15.0

        // Solar noon (approximate, adjusted for longitude)
        // Central European Time zone is UTC+1, with longitude ~15° as reference
        val timezoneOffset = 1.0  // CET
        val longitudeCorrection = (longitude - 15.0) / 15.0
        val solarNoon = 12.0 - longitudeCorrection + timezoneOffset

        // Equation of time correction (simplified)
        val b = 2 * PI * (dayOfYear - 81) / 365.0
        val eot = 9.87 * sin(2 * b) - 7.53 * cos(b) - 1.5 * sin(b)  // minutes
        val solarNoonCorrected = solarNoon - eot / 60.0

        val sunrise = solarNoonCorrected - daylightHours / 2
        val sunset = solarNoonCorrected + daylightHours / 2

        return SunTimes(
            sunrise = sunrise.coerceIn(0.0, 24.0),
            sunset = sunset.coerceIn(0.0, 24.0),
            solarNoon = solarNoonCorrected.coerceIn(0.0, 24.0)
        )
    }

    /**
     * Get current sun position including progress along the day arc.
     */
    fun getSunPosition(latitude: Double, longitude: Double): SunPosition {
        val calendar = Calendar.getInstance()
        val dayOfYear = calendar.get(Calendar.DAY_OF_YEAR)
        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        val minute = calendar.get(Calendar.MINUTE)
        val currentHour = hour + minute / 60.0

        val times = calculateSunTimes(dayOfYear, latitude, longitude)
        val isDaytime = currentHour >= times.sunrise && currentHour <= times.sunset

        val progress = if (isDaytime) {
            (currentHour - times.sunrise) / (times.sunset - times.sunrise)
        } else if (currentHour < times.sunrise) {
            0.0  // Before sunrise
        } else {
            1.0  // After sunset
        }

        return SunPosition(
            times = times,
            currentHour = currentHour,
            progress = progress.coerceIn(0.0, 1.0),
            isDaytime = isDaytime
        )
    }

    /**
     * Format hour as HH:MM string.
     */
    fun formatTime(hour: Double): String {
        val h = hour.toInt()
        val m = ((hour - h) * 60).toInt()
        return String.format("%d:%02d", h, m)
    }
}
