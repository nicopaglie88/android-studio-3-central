package it.roadpilot.ui

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

class WeatherOutlookTest {
    private val now = Instant.parse("2026-01-15T17:00:00Z")
    private fun period(from: Long, length: Long, rain: Int = 20) = ForecastPeriod(
        now.plusSeconds(from), now.plusSeconds(from + length), WeatherSky.CLOUDY, 7, rain
    )

    @Test fun showsAtMostThreeRealConsecutiveHours() {
        val values = (0L..4L).map { period(it * 3600, 3600) }
        assertEquals(UpcomingForecast(values.take(3), true), upcomingForecast(now, values.reversed()))
    }

    @Test fun labelsNextNonHourlyPeriodRatherThanInventingHours() {
        val range = period(7200, 21600)
        assertEquals(UpcomingForecast(listOf(range), false), upcomingForecast(now, listOf(range)))
    }

    @Test fun staleInvalidOrContradictoryDataAreNotShown() {
        val values = listOf(period(-3600, 3600), period(0, 3600, 101),
            period(3600, 3600, 25), period(3600, 3600, 45))
        assertEquals(UpcomingForecast(emptyList(), false), upcomingForecast(now, values))
    }

    @Test fun longGapsAreNotFilled() {
        val first = period(0, 3600)
        assertEquals(UpcomingForecast(listOf(first), true),
            upcomingForecast(now, listOf(first, period(7200, 3600))))
    }
}
