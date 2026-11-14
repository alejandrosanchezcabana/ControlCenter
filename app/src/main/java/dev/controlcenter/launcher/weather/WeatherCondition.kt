package dev.controlcenter.launcher.weather

import androidx.annotation.StringRes
import dev.controlcenter.launcher.R

/** Coarse conditions for WMO weather codes, as returned by Open-Meteo. */
enum class WeatherCondition(@param:StringRes val day: Int, @param:StringRes val night: Int = day) {
    Clear(R.string.weather_sunny, R.string.weather_clear),
    MostlyClear(R.string.weather_mostly_sunny, R.string.weather_mostly_clear),
    PartlyCloudy(R.string.weather_partly_cloudy),
    Cloudy(R.string.weather_cloudy),
    Fog(R.string.weather_fog),
    Drizzle(R.string.weather_drizzle),
    Rain(R.string.weather_rain),
    Showers(R.string.weather_showers),
    Snow(R.string.weather_snow),
    Thunderstorm(R.string.weather_thunderstorm),
    Unknown(R.string.weather_unknown);

    @StringRes
    fun label(isDay: Boolean): Int = if (isDay) day else night

    companion object {
        /** https://open-meteo.com/en/docs, "WMO Weather interpretation codes". */
        fun fromWmo(code: Int): WeatherCondition = when (code) {
            0 -> Clear
            1 -> MostlyClear
            2 -> PartlyCloudy
            3 -> Cloudy
            45, 48 -> Fog
            51, 53, 55, 56, 57 -> Drizzle
            61, 63, 65, 66, 67 -> Rain
            80, 81, 82 -> Showers
            71, 73, 75, 77, 85, 86 -> Snow
            95, 96, 99 -> Thunderstorm
            else -> Unknown
        }
    }
}
