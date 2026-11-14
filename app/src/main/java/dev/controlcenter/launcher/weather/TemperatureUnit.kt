package dev.controlcenter.launcher.weather

import androidx.core.text.util.LocalePreferences
import java.util.Locale

/** Celsius or Fahrenheit for the weather pill. */
object TemperatureUnit {

    /** Countries that use Fahrenheit day to day. */
    private val FAHRENHEIT_COUNTRIES = setOf("US", "LR", "BS", "BZ", "KY", "PW", "FM", "MH")

    /**
     * An explicit regional preference ([explicit], from Settings → Regional preferences) wins;
     * otherwise the [country] the phone is in decides.
     */
    fun useFahrenheit(explicit: String, country: String): Boolean = when (explicit) {
        LocalePreferences.TemperatureUnit.FAHRENHEIT -> true
        LocalePreferences.TemperatureUnit.CELSIUS, LocalePreferences.TemperatureUnit.KELVIN -> false
        else -> country.uppercase(Locale.ROOT) in FAHRENHEIT_COUNTRIES
    }
}
