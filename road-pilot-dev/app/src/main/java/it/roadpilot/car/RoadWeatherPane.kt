package it.roadpilot.car

import androidx.car.app.model.Action
import androidx.car.app.model.CarIcon
import androidx.car.app.model.Header
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Row
import androidx.core.graphics.drawable.IconCompat
import it.roadpilot.R
import it.roadpilot.ui.ForecastPeriod
import it.roadpilot.ui.WeatherSky
import it.roadpilot.ui.upcomingForecast
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Weather-only prototype. Not registered on the existing navigation or phone DEV services. */
internal fun roadWeatherPane(
    context: android.content.Context,
    city: String?,
    now: Instant,
    periods: List<ForecastPeriod>
): PaneTemplate {
    val pane = Pane.Builder()
    val selection = if (city.isNullOrBlank()) null else upcomingForecast(now, periods)
    if (selection == null || selection.periods.isEmpty()) {
        pane.addRow(Row.Builder().setTitle("Previsioni non disponibili")
            .addText("Nessuna previsione valida per la località selezionata").build())
    } else {
        val time = DateTimeFormatter.ofPattern("HH:mm", Locale.ITALY).withZone(ZoneId.of("Europe/Rome"))
        selection.periods.take(3).forEach { w ->
            val start = time.format(w.start)
            val label = if (selection.hourly) start else start + " – " + time.format(w.end)
            val row = Row.Builder().setTitle(label).addText(listOfNotNull(
                w.sky.label.takeIf { w.sky != WeatherSky.UNKNOWN },
                w.temperatureC?.let { it.toString() + " °C" },
                w.rainChance?.let { "Pioggia " + it + "%" }
            ).joinToString(" · "))
            val icon = when (w.sky) {
                WeatherSky.CLEAR -> R.drawable.ic_forecast_sun
                WeatherSky.CLOUDY -> R.drawable.ic_forecast_cloud
                WeatherSky.RAIN -> R.drawable.ic_forecast_rain
                WeatherSky.UNKNOWN -> null
            }
            if (icon != null) row.setImage(CarIcon.Builder(IconCompat.createWithResource(context, icon)).build())
            pane.addRow(row.build())
        }
    }
    val title = if (city.isNullOrBlank()) "Meteo" else "Meteo · " + city
    return PaneTemplate.Builder(pane.build())
        .setHeader(Header.Builder().setTitle(title).setStartHeaderAction(Action.BACK).build())
        .build()
}
