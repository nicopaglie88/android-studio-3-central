package it.roadpilot.ui

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URL
import javax.net.ssl.HttpsURLConnection

/** Public approximate city centres, never derived from GPS or saved personal locations. */
internal enum class WeatherDevCity(val label: String, val centre: String) {
    FLORENCE("Firenze", "latitude=43.77&longitude=11.26"),
    VERONA("Verona", "latitude=45.44&longitude=10.99")
}

internal suspend fun loadWeatherDev(city: WeatherDevCity): List<ForecastPeriod> = withContext(Dispatchers.IO) {
    val endpoint = "https://api.open-meteo.com/v1/forecast?" + city.centre +
        "&hourly=temperature_2m,precipitation_probability,weather_code&forecast_hours=4&timezone=UTC"
    val request = URL(endpoint).openConnection() as HttpsURLConnection
    request.instanceFollowRedirects = false
    request.connectTimeout = 7000
    request.readTimeout = 7000
    request.setRequestProperty("Accept", "application/json")
    try {
        if (request.responseCode != 200 ||
            request.contentType?.substringBefore(';')?.lowercase() != "application/json" ||
            request.contentLength > 65536) throw IOException("Weather unavailable")
        val bytes = ByteArrayOutputStream()
        request.inputStream.use { input ->
            val buffer = ByteArray(4096)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                if (bytes.size() + n > 65536) throw IOException("Weather body too large")
                bytes.write(buffer, 0, n)
            }
        }
        parseHourlyForecast(bytes.toString(Charsets.UTF_8.name())).ifEmpty { throw IOException("Weather unavailable") }
    } finally {
        request.disconnect()
    }
}
