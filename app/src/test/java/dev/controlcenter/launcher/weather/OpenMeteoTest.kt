package dev.controlcenter.launcher.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class OpenMeteoTest {

    @Test
    fun `url rounds coordinates and picks the unit`() {
        assertEquals(
            "https://api.open-meteo.com/v1/forecast?latitude=40.42&longitude=-3.70" +
                "&current=temperature_2m,weather_code,is_day&temperature_unit=celsius",
            OpenMeteo.currentUrl(40.41678, -3.70379, fahrenheit = false),
        )
        assert(OpenMeteo.currentUrl(1.0, 2.0, fahrenheit = true).endsWith("temperature_unit=fahrenheit"))
    }

    @Test
    fun `parses current weather`() {
        val body = """{"latitude":40.4,"current":{"time":"2026-11-14T12:00","temperature_2m":16.6,"weather_code":2,"is_day":0}}"""
        val weather = OpenMeteo.parseCurrent(body)
        assertEquals(17, weather.temperature)
        assertEquals(WeatherCondition.PartlyCloudy, weather.condition)
        assertFalse(weather.isDay)
    }

    @Test(expected = org.json.JSONException::class)
    fun `rejects unexpected responses`() {
        OpenMeteo.parseCurrent("""{"error":true,"reason":"bad"}""")
    }

    @Test
    fun `maps WMO codes`() {
        assertEquals(WeatherCondition.Clear, WeatherCondition.fromWmo(0))
        assertEquals(WeatherCondition.Fog, WeatherCondition.fromWmo(48))
        assertEquals(WeatherCondition.Showers, WeatherCondition.fromWmo(81))
        assertEquals(WeatherCondition.Snow, WeatherCondition.fromWmo(86))
        assertEquals(WeatherCondition.Thunderstorm, WeatherCondition.fromWmo(99))
        assertEquals(WeatherCondition.Unknown, WeatherCondition.fromWmo(42))
    }
}
