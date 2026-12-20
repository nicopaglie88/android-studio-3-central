import it.evoluzione.evo4.ui.grafici.ChartPoint
import it.evoluzione.evo4.ui.grafici.ChartsStore
import it.evoluzione.evo4.ui.grafici.addChartPoint
import it.evoluzione.evo4.ui.grafici.buildChartState
import it.evoluzione.evo4.ui.grafici.buildChartsUiState
import it.evoluzione.evo4.ui.grafici.formatChartValue
import it.evoluzione.evo4.ui.grafici.parseChartEndDate
import it.evoluzione.evo4.ui.grafici.parseChartPeriod
import it.evoluzione.evo4.ui.grafici.parseChartPoints
import it.evoluzione.evo4.ui.grafici.parseChartSettings
import it.evoluzione.evo4.ui.grafici.persistChartsData
import it.evoluzione.evo4.ui.grafici.removeChartPoint
import it.evoluzione.evo4.ui.grafici.serializeChartPoints
import it.evoluzione.evo4.ui.grafici.serializeChartSettings

/**
 * Verifica host Grafici (P1-19 da mappa checklist R230): giorni
 * vuoti dichiarati e mai riempiti/interpolati, anomalie marcate
 * con regola IQR dichiarata e mai rimosse, periodi estesi solo
 * 7/30/90/365, statistiche sui soli valori validi, persistenza
 * roundtrip/tollerante.
 */
fun main() {
    val values = listOf(100.0, 102.0, 98.0, 101.0, 99.0, 100.0, 102.0, 98.0, 100.0, 200.0)
    val points = values.mapIndexed { i, v -> ChartPoint("2026-12-%02d".format(i + 1), v) }
    val s = buildChartState(points, 30, "2026-12-10")
    check(s.slots.size == 30 && s.periodDays == 30 && s.endDate == "2026-12-10") { "finestra 30 giorni completa: ${s.slots.size}" }
    check(s.validCount == 10 && s.emptyCount == 20) { "validi/vuoti dichiarati: ${s.validCount}/${s.emptyCount}" }
    check(s.slots.first().date == "2026-11-11" && s.slots.first().isEmpty && s.slots.first().value == null) { "giorno vuoto dichiarato, mai zero/interpolato: ${s.slots.first()}" }
    // IQR: Q1=99, Q3=102, recinti 94,5-106,5 -> solo 200 anomalo
    check(s.anomaliesEvaluable && s.anomalyDates == listOf("2026-12-10")) { "anomalia IQR marcata: ${s.anomalyDates}" }
    check(s.slots.last().isAnomaly && s.slots.last().value == 200.0) { "anomalia resta nel grafico: ${s.slots.last()}" }
    check(s.minValue == 98.0 && s.maxValue == 200.0 && s.meanValue == 110.0) { "statistiche sui soli validi, anomalia inclusa: ${s.minValue}/${s.maxValue}/${s.meanValue}" }
    check(s.anomalyLine.contains("mai rimosse") && s.periodLine.contains("mai riempiti")) { "regole dichiarate: ${s.anomalyLine} | ${s.periodLine}" }

    // Periodi estesi: 7, 90 e 365 con finestre complete di slot
    val w7 = buildChartState(points, 7, "2026-12-10")
    check(w7.slots.size == 7 && w7.slots.first().date == "2026-12-04" && w7.validCount == 7 && w7.emptyCount == 0) { "periodo 7: ${w7.slots.size}/${w7.validCount}" }
    val w365 = buildChartState(points, 365, "2026-12-10")
    check(w365.slots.size == 365 && w365.validCount == 10 && w365.emptyCount == 355) { "periodo esteso 365: ${w365.slots.size}/${w365.emptyCount}" }
    val w90 = buildChartState(emptyList(), 90, "2026-12-10")
    check(w90.slots.size == 90 && w90.validCount == 0 && w90.emptyCount == 90 && w90.meanValue == null) { "periodo 90 tutto vuoto onesto: ${w90.statusText}" }
    check(w90.statusText.contains("tutti i giorni vuoti dichiarati")) { "vuoto totale dichiarato: ${w90.statusText}" }

    // Periodo non ammesso e data finale non valida: rifiuto dichiarato, mai corretti
    val badPeriod = buildChartState(points, 14, "2026-12-10")
    check(badPeriod.slots.isEmpty() && badPeriod.periodLine.contains("non ammesso")) { "periodo 14 rifiutato: ${badPeriod.periodLine}" }
    val badEnd = buildChartState(points, 30, "2026-02-30")
    check(badEnd.slots.isEmpty() && badEnd.periodLine.contains("non valida")) { "data finale irreale rifiutata: ${badEnd.periodLine}" }

    // Pochi valori: anomalie non valutabili dichiarate, nessun punto marcato
    val few = buildChartState(listOf(ChartPoint("2026-12-09", 10.0), ChartPoint("2026-12-10", 9999.0)), 7, "2026-12-10")
    check(!few.anomaliesEvaluable && few.anomalyDates.isEmpty() && few.slots.none { it.isAnomaly }) { "sotto 4 valori nessuna anomalia marcata: ${few.anomalyLine}" }
    check(few.anomalyReason!!.contains("almeno 4 valori validi")) { "motivo dichiarato: ${few.anomalyReason}" }

    // Rifiuti, sostituzione stessa data, fuori periodo e giorno senza dato
    val messy = buildChartState(
        listOf(
            ChartPoint("2026-02-30", 5.0),
            ChartPoint("2026-12-06", Double.NaN),
            ChartPoint("2026-12-06", 50.0),
            ChartPoint("2026-12-06", 55.0),
            ChartPoint("2026-11-01", 70.0),
            ChartPoint("2026-12-07", null),
            ChartPoint("2026-12-08", 60.0),
        ),
        7, "2026-12-10",
    )
    check(messy.rejectedPoints == 2 && messy.replacedSameDay == 1 && messy.outOfPeriodPoints == 1) { "rifiuti/sostituiti/fuori periodo: ${messy.rejectedPoints}/${messy.replacedSameDay}/${messy.outOfPeriodPoints}" }
    check(messy.slots.first { it.date == "2026-12-06" }.value == 55.0) { "stessa data vince l'ultima fornita" }
    check(messy.slots.first { it.date == "2026-12-07" }.isEmpty) { "valore null = giorno vuoto dichiarato, non rifiuto" }
    check(messy.validCount == 2 && messy.emptyCount == 5) { "conteggi onesti: ${messy.validCount}/${messy.emptyCount}" }

    // Persistenza roundtrip e tollerante
    val src = listOf(ChartPoint("2026-12-01", 100.0), ChartPoint("2026-12-02", null))
    check(parseChartPoints(serializeChartPoints(src)) == src) { "roundtrip punti con giorno senza dato" }
    val tolerant = parseChartPoints("riga-corrotta\n2026-12-01|100.0\n2026-02-30|5\n2026-12-03|abc\n2026-12-04|")
    check(tolerant.size == 2 && tolerant[0].value == 100.0 && tolerant[1].value == null) { "parse tollerante: $tolerant" }
    check(parseChartPoints(null).isEmpty() && parseChartPoints("").isEmpty()) { "parse vuoti onesti" }

    println("ChartsCheck OK: giorni vuoti dichiarati e mai riempiti o interpolati, anomalie marcate con recinti IQR dichiarati e mai rimosse, periodi estesi solo 7/30/90/365 con finestre complete, statistiche sui soli valori validi, rifiuti/sostituzioni/fuori periodo conteggiati, persistenza roundtrip/tollerante")

    // Stato schermata (passo 120): operazioni dichiarate e salvataggio via store
    val a1 = addChartPoint(emptyList(), ChartPoint("2026-12-01", 100.0))
    check(a1.reason == null && !a1.replacedSameDay && a1.points.size == 1) { "aggiunta punto: $a1" }
    val a2 = addChartPoint(a1.points, ChartPoint("2026-12-01", 101.0))
    check(a2.reason == null && a2.replacedSameDay && a2.points.size == 1 && a2.points.first().value == 101.0) { "stessa data sostituisce dichiarato: $a2" }
    check(addChartPoint(a1.points, ChartPoint("2026-02-30", 5.0)).reason!!.contains("non valida")) { "data irreale rifiutata" }
    check(addChartPoint(a1.points, ChartPoint("2026-12-02", Double.NaN)).reason!!.contains("non finito")) { "valore non finito rifiutato" }
    val aNull = addChartPoint(a1.points, ChartPoint("2026-12-02", null))
    check(aNull.reason == null && aNull.points.size == 2) { "valore null ammesso come giorno senza dato: $aNull" }
    val r1 = removeChartPoint(a2.points, "2026-12-01")
    check(r1.reason == null && r1.points.isEmpty()) { "rimozione punto: $r1" }
    check(removeChartPoint(a2.points, "2026-01-01").reason!!.contains("Nessun punto")) { "rimozione assente rifiutata" }
    check(parseChartPeriod("30") == 30 && parseChartPeriod("14") == null && parseChartPeriod(null) == null && parseChartPeriod("abc") == null) { "periodo parse dichiarato" }
    check(parseChartEndDate("2026-12-10") == "2026-12-10" && parseChartEndDate("2026-02-30") == null && parseChartEndDate("") == null) { "data finale parse dichiarata" }
    check(formatChartValue(110.0) == "110" && formatChartValue(98.5) == "98,5" && formatChartValue(98.25) == "98,25") { "formato valore italiano: ${formatChartValue(98.5)}" }
    check(parseChartSettings(serializeChartSettings(90, "2026-12-10"), 30, "2026-01-01") == (90 to "2026-12-10")) { "impostazioni roundtrip" }
    check(parseChartSettings("14|2026-02-30", 30, "2026-01-01") == (30 to "2026-01-01")) { "impostazioni tolleranti sui default dichiarati" }
    check(parseChartSettings(null, 7, "2026-01-01") == (7 to "2026-01-01")) { "impostazioni assenti = default dichiarati" }

    class MemStore : ChartsStore {
        var pointsRaw: String? = null
        var settingsRaw: String? = null
        override fun readPointsRaw(): String? = pointsRaw
        override fun writePointsRaw(raw: String) { pointsRaw = raw }
        override fun readSettingsRaw(): String? = settingsRaw
        override fun writeSettingsRaw(raw: String) { settingsRaw = raw }
    }
    val store = MemStore()
    val ui = persistChartsData(store, points, 30, "2026-12-10", "salvato")
    check(ui.savedMessage == "salvato" && ui.statusText == s.statusText && !ui.sourcesConnected) { "stato schermata derivato: $ui" }
    check(parseChartPoints(store.pointsRaw) == points && parseChartSettings(store.settingsRaw, 7, "2026-01-01") == (30 to "2026-12-10")) { "rilettura esatta da store" }
    val emptyUi = buildChartsUiState(emptyList(), 30, "2026-12-10")
    check(emptyUi.chart.validCount == 0 && emptyUi.statusText.contains("tutti i giorni vuoti dichiarati")) { "stato schermata vuoto onesto" }

    println("ChartsCheck OK: stato schermata con grafico derivato e vuoto dichiarato, aggiunta con sostituzione stessa data dichiarata e rifiuti, valore vuoto come giorno senza dato, periodo/data finale solo dichiarati, salvataggio via store con rilettura esatta di punti e impostazioni")
}
