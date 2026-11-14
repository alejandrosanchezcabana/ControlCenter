package dev.controlcenter.launcher.weather

import androidx.core.text.util.LocalePreferences.TemperatureUnit.CELSIUS
import androidx.core.text.util.LocalePreferences.TemperatureUnit.FAHRENHEIT
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TemperatureUnitTest {

    @Test
    fun `country decides when there is no explicit preference`() {
        assertFalse(TemperatureUnit.useFahrenheit(explicit = "", country = "es"))
        assertTrue(TemperatureUnit.useFahrenheit(explicit = "", country = "us"))
        assertFalse(TemperatureUnit.useFahrenheit(explicit = "", country = ""))
    }

    @Test
    fun `explicit preference wins over the country`() {
        assertTrue(TemperatureUnit.useFahrenheit(explicit = FAHRENHEIT, country = "es"))
        assertFalse(TemperatureUnit.useFahrenheit(explicit = CELSIUS, country = "us"))
    }
}
