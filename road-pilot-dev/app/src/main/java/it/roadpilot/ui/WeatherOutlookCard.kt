package it.roadpilot.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun WeatherOutlookCard() {
    var sample by remember { mutableStateOf(false) }
    val format = remember {
        DateTimeFormatter.ofPattern("EEE HH:mm", Locale.ITALY).withZone(ZoneId.of("Europe/Rome"))
    }
    val outlook = remember(sample) {
        val sampleNow = Instant.parse("2026-01-15T17:00:00Z")
        val entries = if (sample) listOf(
            ForecastPeriod(sampleNow, sampleNow.plusSeconds(3600), WeatherSky.CLOUDY, 8, 10),
            ForecastPeriod(sampleNow.plusSeconds(3600), sampleNow.plusSeconds(7200), WeatherSky.CLOUDY, 7, 20),
            ForecastPeriod(sampleNow.plusSeconds(7200), sampleNow.plusSeconds(10800), WeatherSky.RAIN, 6, 70)
        ) else emptyList()
        upcomingForecast(if (sample) sampleNow else Instant.now(), entries)
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color(0xFF17212A),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("METEO · PROSSIME ORE", color = MaterialTheme.colorScheme.primary,
                fontSize = 12.sp, fontWeight = FontWeight.Bold)
            if (sample) Text("DATI DIMOSTRATIVI · non usare per decidere il viaggio",
                color = Color(0xFFFFC16C), fontSize = 11.sp)
            if (outlook.periods.isEmpty()) {
                Text("Previsioni non disponibili", fontWeight = FontWeight.SemiBold)
                Text("Fonte meteo non ancora collegata", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                if (!outlook.hourly) Text("Prossima fascia disponibile")
                outlook.periods.forEach { period ->
                    val time = if (outlook.hourly) format.format(period.start)
                        else format.format(period.start) + " – " + format.format(period.end)
                    val details = listOfNotNull(
                        period.sky.label.takeIf { period.sky != WeatherSky.UNKNOWN },
                        period.temperatureC?.let { it.toString() + " °C" },
                        period.rainChance?.let { "Pioggia " + it + "%" }
                    ).joinToString(" · ")
                    Text(time, fontWeight = FontWeight.SemiBold)
                    Text(details, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            TextButton(onClick = { sample = !sample }) {
                Text(if (sample) "Chiudi esempio" else "Mostra esempio meteo")
            }
        }
    }
}
