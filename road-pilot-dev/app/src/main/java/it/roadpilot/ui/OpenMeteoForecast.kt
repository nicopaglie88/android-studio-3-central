package it.roadpilot.ui

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeParseException
import kotlin.math.roundToInt

/**
 * Offline decoder for Open-Meteo's documented Weather Forecast schema.
 * A caller must use an attributed, approved source and request timezone=UTC.
 * No network, permissions, location lookup or live alert generation here.
 */
internal fun parseHourlyForecast(payload: String): List<ForecastPeriod> {
    if (payload.length !in 2..65536) return emptyList()
    try {
        val root = JSONObject(payload)
        if (root.opt("utc_offset_seconds") != 0) return emptyList()
        val units = root.optJSONObject("hourly_units") ?: return emptyList()
        if (units.optString("time") != "iso8601" || units.optString("temperature_2m") != "°C" ||
            units.optString("precipitation_probability") != "%") return emptyList()
        val hourly = root.optJSONObject("hourly") ?: return emptyList()
        val time = hourly.optJSONArray("time") ?: return emptyList()
        val temp = hourly.optJSONArray("temperature_2m") ?: return emptyList()
        val rain = hourly.optJSONArray("precipitation_probability") ?: return emptyList()
        val code = hourly.optJSONArray("weather_code") ?: return emptyList()
        val size = time.length()
        if (size !in 1..72 || listOf(temp, rain, code).any { it.length() != size }) return emptyList()

        val result = ArrayList<ForecastPeriod>(size)
        var previous: Instant? = null
        for (i in 0 until size) {
            val value = time.opt(i) as? String ?: return emptyList()
            if (!Regex("""\d{4}-\d{2}-\d{2}T\d{2}:00""").matches(value)) return emptyList()
            val start = LocalDateTime.parse(value).toInstant(ZoneOffset.UTC)
            if (previous?.let { start <= it } == true) return emptyList()
            previous = start
            val degrees = temp.numberAt(i)?.takeIf { it in -80.0..60.0 }?.roundToInt()
            val chance = rain.numberAt(i)?.takeIf { it in 0.0..100.0 && it == it.toInt().toDouble() }?.toInt()
            val sky = when (code.numberAt(i)) {
                0.0 -> WeatherSky.CLEAR
                1.0, 2.0, 3.0 -> WeatherSky.CLOUDY
                51.0, 53.0, 55.0, 56.0, 57.0, 61.0, 63.0, 65.0, 66.0, 67.0, 80.0, 81.0, 82.0 ->
                    WeatherSky.RAIN
                else -> WeatherSky.UNKNOWN
            }
            if (degrees != null || chance != null || sky != WeatherSky.UNKNOWN)
                result.add(ForecastPeriod(start, start.plusSeconds(3600), sky, degrees, chance))
        }
        return result
    } catch (_: JSONException) {
        return emptyList()
    } catch (_: DateTimeParseException) {
        return emptyList()
    }
}

private fun JSONArray.numberAt(index: Int): Double? =
    (opt(index) as? Number)?.toDouble()?.takeIf { it.isFinite() }
