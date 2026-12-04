package it.roadpilot.ui

import java.time.Duration
import java.time.Instant

internal enum class WeatherSky(val label: String) {
    CLEAR("Sereno"), CLOUDY("Nuvoloso"), RAIN("Pioggia"), UNKNOWN("Condizioni non disponibili")
}

internal data class ForecastPeriod(
    val start: Instant,
    val end: Instant,
    val sky: WeatherSky,
    val temperatureC: Int?,
    val rainChance: Int?
)

internal data class UpcomingForecast(val periods: List<ForecastPeriod>, val hourly: Boolean)

internal fun upcomingForecast(now: Instant, input: List<ForecastPeriod>): UpcomingForecast {
    val hour = Duration.ofHours(1)
    val horizon = now.plus(Duration.ofHours(3))
    val valid = input.filter {
        it.start >= now && it.end > it.start &&
            Duration.between(it.start, it.end) <= Duration.ofDays(1) &&
            (it.temperatureC == null || it.temperatureC in -80..60) &&
            (it.rainChance == null || it.rainChance in 0..100) &&
            (it.sky != WeatherSky.UNKNOWN || it.temperatureC != null || it.rainChance != null)
    }.distinct().groupBy { it.start }.values.mapNotNull { it.singleOrNull() }.sortedBy { it.start }
    val distinctHourly = valid.filter { it.start <= horizon && Duration.between(it.start, it.end) == hour }
    val first = distinctHourly.firstOrNull()
    if (first != null) {
        val contiguous = ArrayList<ForecastPeriod>(3)
        var next = first.start
        for (period in distinctHourly) {
            if (period.start != next || contiguous.size == 3) break
            contiguous.add(period)
            next = period.end
        }
        return UpcomingForecast(contiguous, hourly = true)
    }
    return UpcomingForecast(valid.take(1), hourly = false)
}
