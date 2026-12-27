package it.roadpilot.car

import androidx.car.app.model.Action
import androidx.car.app.model.Header
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Row
import it.roadpilot.ui.DpcNationalStatus
import java.time.Instant
import java.time.ZoneId
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Historical UI validation only. It has no network/location inputs and cannot issue a live alert. */
internal enum class DpcHistoryLevel(val label: String) {
    NONE("Nessuna allerta"),
    YELLOW("Allerta gialla")
}

internal data class DpcHistoryReading(
    val area: String,
    val date: LocalDate,
    val hydrology: DpcHistoryLevel,
    val storms: DpcHistoryLevel,
    val hydrogeology: DpcHistoryLevel
)

/*
 * Reduced historical sample from PCM / Dipartimento della Protezione Civile (CC BY 4.0).
 * https://github.com/pcm-dpc/DPC-Bollettini-Criticita-Idrogeologica-Idraulica
 * files/topojson/20261201_1415_tomorrow.json, Messina (versante ionico), 2 December 2026.
 * This is a fixed fixture, not a feed or confirmation that the selected city is in this zone.
 */
internal val historicalDpcQa = DpcHistoryReading(
    "Versante ionico nord-orientale",
    LocalDate.of(2026, 12, 2),
    DpcHistoryLevel.NONE,
    DpcHistoryLevel.YELLOW,
    DpcHistoryLevel.YELLOW
)

internal fun roadDpcHistoryPane(reading: DpcHistoryReading?): PaneTemplate {
    val pane = Pane.Builder()
    if (reading == null) {
        pane.addRow(Row.Builder().setTitle("Bollettino non disponibile")
            .addText("Nessuna informazione per questa prova").build())
    } else {
        val date = reading.date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ITALY))
        pane.addRow(Row.Builder().setTitle("Dati storici del " + date)
            .addText(reading.area)
            .addText("Protezione Civile · non attuale").build())
        pane.addRow(Row.Builder().setTitle("Temporali · " + reading.storms.label)
            .addText("Idrogeologico · " + reading.hydrogeology.label).build())
        pane.addRow(Row.Builder().setTitle("Idraulico · " + reading.hydrology.label).build())
    }
    return PaneTemplate.Builder(pane.build())
        .setHeader(Header.Builder().setTitle("Bollettino storico (test)")
            .setStartHeaderAction(Action.BACK).build()).build()
}


/** Weather-category QA; a national zone bulletin, not a road-specific safety determination. */
internal fun roadDpcNationalPane(
    city: String,
    now: Instant,
    status: DpcNationalStatus,
    loading: Boolean
): PaneTemplate {
    val pane = Pane.Builder()
    val zone = ZoneId.of("Europe/Rome")
    val valid = (status as? DpcNationalStatus.Published)?.takeIf {
        it.date == now.atZone(zone).toLocalDate() && it.issued <= now
    }
    when {
        loading -> pane.addRow(Row.Builder().setTitle("Verifica del bollettino in corso").build())
        valid != null -> {
            val day = DateTimeFormatter.ofPattern("dd/MM · HH:mm", Locale.ITALY)
            pane.addRow(Row.Builder().setTitle(city + " · zona DPC").addText(valid.area)
                .addText("Protezione Civile · emissione " + valid.issued.atZone(zone).format(day)).build())
            pane.addRow(Row.Builder().setTitle("Temporali · " + valid.storms.label)
                .addText("Idrogeologico · " + valid.hydrogeology.label).build())
            pane.addRow(Row.Builder().setTitle("Idraulico · " + valid.hydrology.label)
                .addText("Dato di zona, non della singola strada").build())
        }
        status == DpcNationalStatus.Ambiguous -> pane.addRow(Row.Builder().setTitle("Zona non univoca")
            .addText("Il comune compare in più zone del bollettino").build())
        else -> pane.addRow(Row.Builder().setTitle("Bollettino non disponibile")
            .addText("Dati mancanti, scaduti o verifica non riuscita").build())
    }
    return PaneTemplate.Builder(pane.build())
        .setHeader(Header.Builder().setTitle("Bollettino nazionale")
            .setStartHeaderAction(Action.BACK).build()).build()
}
