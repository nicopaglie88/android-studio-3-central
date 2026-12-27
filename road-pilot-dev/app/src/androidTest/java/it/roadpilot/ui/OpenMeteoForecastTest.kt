package it.roadpilot.ui

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

class OpenMeteoForecastTest {
    private val sample = """
        {"utc_offset_seconds":0,"hourly_units":{"time":"iso8601","temperature_2m":"°C","precipitation_probability":"%"},
         "hourly":{"time":["2026-01-15T17:00","2026-01-15T18:00"],
           "temperature_2m":[8.3,7],"precipitation_probability":[10,20],"weather_code":[3,61]}}
    """.trimIndent()

    @Test fun documentedUtcResponseFeedsTheExistingOutlook() {
        val values = parseHourlyForecast(sample)
        assertEquals(2, values.size)
        assertEquals(WeatherSky.RAIN, values[1].sky)
        assertEquals(Instant.parse("2026-01-15T17:00:00Z"), values[0].start)
        assertEquals(UpcomingForecast(values, true), upcomingForecast(values[0].start, values))
    }
    @Test fun wrongTimezoneOrUnitsAreRejected() {
        assertTrue(parseHourlyForecast(sample.replace("seconds\":0", "seconds\":3600")).isEmpty())
        assertTrue(parseHourlyForecast(sample.replace("°C", "°F")).isEmpty())
    }
    @Test fun inconsistentOrOutOfOrderTimestampsAreRejected() {
        assertTrue(parseHourlyForecast(sample.replace("8.3,7", "8.3")).isEmpty())
        assertTrue(parseHourlyForecast(sample.replace("T18:00", "T17:00")).isEmpty())
    }
    @Test fun unavailableValuesAreNotInvented() {
        val values = parseHourlyForecast(sample.replace("8.3,7", "null,7").replace("10,20", "101,20"))
        assertEquals(2, values.size)
        assertNull(values[0].temperatureC)
        assertNull(values[0].rainChance)
    }
    @Test fun malformedOrExcessiveBodyIsRejected() {
        assertTrue(parseHourlyForecast("{]").isEmpty())
        assertTrue(parseHourlyForecast(" ".repeat(65537)).isEmpty())
    }
}
