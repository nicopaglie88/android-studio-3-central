package it.evoluzione.evo4.ui.grafici

import java.time.LocalDate
import kotlin.math.abs

/**
 * Logica pura dei GRAFICI (checklist P1-19: «Grafici: giorni vuoti,
 * anomalie marcate e periodi estesi»).
 *
 * Regole oneste e deterministiche:
 * - nessuna rete/Android API: i punti (data, valore) sono forniti
 *   dal chiamante; nessun valore viene inventato, interpolato o
 *   preso da un database;
 * - PERIODI ESTESI: solo 7, 30, 90 o 365 giorni dichiarati; un
 *   periodo diverso e' rifiutato con motivo dichiarato, mai
 *   corretto in silenzio. La finestra finisce alla data finale
 *   dichiarata (inclusa) e contiene un giorno-slot per ogni data;
 * - GIORNI VUOTI: ogni data della finestra senza un valore valido
 *   e' uno slot VUOTO dichiarato (valore null), conteggiato e
 *   mostrato come vuoto: mai riempito con zero, mai interpolato
 *   dai giorni vicini, mai nascosto accorciando il grafico;
 * - punto valido: data di calendario reale AAAA-MM-GG e valore
 *   finito; data non valida o valore non finito = rifiuto
 *   dichiarato e conteggiato; valore null = giorno dichiarato
 *   senza dato (slot vuoto, non un rifiuto); stessa data con piu'
 *   valori validi: vince l'ULTIMA occorrenza fornita (dichiarato),
 *   le altre sono conteggiate come sostituite; punti fuori dalla
 *   finestra sono conteggiati come fuori periodo, mai disegnati;
 * - ANOMALIE MARCATE: regola dichiarata dei recinti IQR di Tukey
 *   sui soli valori validi della finestra: un valore e' anomalia
 *   marcata se < Q1 - 1,5xIQR o > Q3 + 1,5xIQR. Servono almeno 4
 *   valori validi: con meno dati le anomalie sono NON valutabili
 *   con motivo dichiarato e nessun punto viene marcato. Le
 *   anomalie restano nel grafico e nelle statistiche (marcate,
 *   mai rimosse ne' corrette in silenzio);
 * - STATISTICHE (minimo, massimo, media) calcolate sui soli
 *   valori validi della finestra; nessun valore valido = non
 *   calcolabili con motivo dichiarato.
 * Nessuna rete, nessun Android API in questo file.
 */

data class ChartPoint(
    /** Data ISO AAAA-MM-GG del valore. */
    val date: String,
    /** Valore dichiarato; null = giorno dichiarato senza dato. */
    val value: Double?,
)

data class ChartSlot(
    val date: String,
    /** Valore valido del giorno; null = giorno vuoto dichiarato. */
    val value: Double?,
    val isAnomaly: Boolean,
) {
    val isEmpty: Boolean get() = value == null
}

data class ChartState(
    /** Uno slot per ogni giorno della finestra, in ordine di data. */
    val slots: List<ChartSlot>,
    /** Periodo dichiarato in giorni (0 se il periodo e' stato rifiutato). */
    val periodDays: Int,
    /** Data finale dichiarata AAAA-MM-GG (null se non valida/rifiutata). */
    val endDate: String?,
    /** Giorni con valore valido nella finestra. */
    val validCount: Int,
    /** Giorni vuoti dichiarati nella finestra (mai riempiti). */
    val emptyCount: Int,
    /** Punti rifiutati (data non valida o valore non finito). */
    val rejectedPoints: Int,
    /** Valori sostituiti da uno piu' recente con la stessa data. */
    val replacedSameDay: Int,
    /** Punti validi fuori dalla finestra, conteggiati e non disegnati. */
    val outOfPeriodPoints: Int,
    /** Date delle anomalie marcate, in ordine. */
    val anomalyDates: List<String>,
    /** true se la regola IQR era applicabile (almeno 4 valori validi). */
    val anomaliesEvaluable: Boolean,
    val anomalyReason: String?,
    val minValue: Double?,
    val maxValue: Double?,
    val meanValue: Double?,
    val periodLine: String,
    val anomalyLine: String,
    val statusText: String,
)

/** Periodi estesi ammessi e dichiarati per i grafici. */
val ChartPeriodsDays: List<Int> = listOf(7, 30, 90, 365)

private fun parseIsoDay(text: String?): LocalDate? {
    if (text.isNullOrBlank()) return null
    return runCatching { LocalDate.parse(text.trim()) }.getOrNull()
}

private fun median(sorted: List<Double>): Double {
    val n = sorted.size
    return if (n % 2 == 1) sorted[n / 2] else (sorted[n / 2 - 1] + sorted[n / 2]) / 2.0
}

/**
 * Costruisce lo stato del grafico per la finestra dichiarata.
 * @param points punti forniti dal chiamante (qualsiasi ordine)
 * @param periodDays periodo: solo 7, 30, 90 o 365
 * @param endDate data finale della finestra AAAA-MM-GG (inclusa)
 */
fun buildChartState(
    points: List<ChartPoint>,
    periodDays: Int,
    endDate: String,
): ChartState {
    val end = parseIsoDay(endDate)
    if (periodDays !in ChartPeriodsDays || end == null) {
        val reason = when {
            periodDays !in ChartPeriodsDays ->
                "periodo di $periodDays giorni non ammesso: periodi dichiarati solo 7, 30, 90 o 365 giorni, mai corretti in silenzio"
            else ->
                "data finale «$endDate» non valida (serve AAAA-MM-GG, data di calendario reale)"
        }
        return ChartState(
            slots = emptyList(),
            periodDays = 0,
            endDate = null,
            validCount = 0,
            emptyCount = 0,
            rejectedPoints = 0,
            replacedSameDay = 0,
            outOfPeriodPoints = 0,
            anomalyDates = emptyList(),
            anomaliesEvaluable = false,
            anomalyReason = "anomalie non valutabili: $reason",
            minValue = null,
            maxValue = null,
            meanValue = null,
            periodLine = "Grafico non calcolabile: $reason",
            anomalyLine = "Anomalie: non valutabili, $reason",
            statusText = "Grafico non calcolabile: $reason",
        )
    }

    val start = end.minusDays((periodDays - 1).toLong())

    var rejected = 0
    var replaced = 0
    var outOfPeriod = 0
    val byDate = LinkedHashMap<LocalDate, Double>()
    for (p in points) {
        val day = parseIsoDay(p.date)
        if (day == null) { rejected++; continue }
        val v = p.value
        if (v == null) continue // giorno dichiarato senza dato: slot vuoto, non un rifiuto
        if (!v.isFinite()) { rejected++; continue }
        if (day.isBefore(start) || day.isAfter(end)) { outOfPeriod++; continue }
        if (byDate.put(day, v) != null) replaced++
    }

    val validValues = byDate.values.sorted()

    // Anomalie: recinti IQR di Tukey, solo con almeno 4 valori validi
    var anomalyReason: String? = null
    var lowerFence: Double? = null
    var upperFence: Double? = null
    if (validValues.size < 4) {
        anomalyReason = "anomalie non valutabili: servono almeno 4 valori validi nella finestra, presenti ${validValues.size}, nessun punto marcato"
    } else {
        val n = validValues.size
        val lowerHalf = validValues.subList(0, n / 2)
        val upperHalf = validValues.subList(if (n % 2 == 1) n / 2 + 1 else n / 2, n)
        val q1 = median(lowerHalf)
        val q3 = median(upperHalf)
        val iqr = q3 - q1
        lowerFence = q1 - 1.5 * iqr
        upperFence = q3 + 1.5 * iqr
    }

    val slots = ArrayList<ChartSlot>(periodDays)
    val anomalyDates = ArrayList<String>()
    var day = start
    while (!day.isAfter(end)) {
        val v = byDate[day]
        val anomaly = v != null && lowerFence != null && upperFence != null &&
            (v < lowerFence || v > upperFence)
        if (anomaly) anomalyDates.add(day.toString())
        slots.add(ChartSlot(day.toString(), v, anomaly))
        day = day.plusDays(1)
    }

    val validCount = byDate.size
    val emptyCount = periodDays - validCount
    val minV = validValues.firstOrNull()
    val maxV = validValues.lastOrNull()
    val meanV = if (validValues.isEmpty()) null else validValues.sum() / validValues.size

    val periodLine = "Periodo: $periodDays giorni, dal $start al $end · $validCount giorni con dato e $emptyCount giorni vuoti dichiarati (mai riempiti con zero o interpolati)" +
        (if (outOfPeriod > 0) " · $outOfPeriod punti fuori periodo conteggiati e non disegnati" else "") +
        (if (replaced > 0) " · $replaced valori sostituiti da uno piu' recente con la stessa data" else "") +
        (if (rejected > 0) " · $rejected punti rifiutati (data non valida o valore non finito)" else "")
    val anomalyLine = when {
        anomalyReason != null -> "Anomalie: $anomalyReason"
        anomalyDates.isEmpty() -> "Anomalie: nessuna oltre i recinti IQR dichiarati (Q1-1,5xIQR, Q3+1,5xIQR) sui $validCount valori validi"
        else -> "Anomalie marcate: ${anomalyDates.size} (${anomalyDates.joinToString(", ")}), oltre i recinti IQR dichiarati; restano nel grafico e nelle statistiche, mai rimosse"
    }
    val statusText = when {
        validCount == 0 -> "Grafico: nessun valore valido nella finestra di $periodDays giorni, tutti i giorni vuoti dichiarati"
        else -> "Grafico su $periodDays giorni: $validCount valori validi, $emptyCount giorni vuoti dichiarati e ${anomalyDates.size} anomalie marcate"
    }

    return ChartState(
        slots = slots,
        periodDays = periodDays,
        endDate = end.toString(),
        validCount = validCount,
        emptyCount = emptyCount,
        rejectedPoints = rejected,
        replacedSameDay = replaced,
        outOfPeriodPoints = outOfPeriod,
        anomalyDates = anomalyDates,
        anomaliesEvaluable = anomalyReason == null,
        anomalyReason = anomalyReason,
        minValue = minV,
        maxValue = maxV,
        meanValue = meanV,
        periodLine = periodLine,
        anomalyLine = anomalyLine,
        statusText = statusText,
    )
}

// ---------- Persistenza tollerante (righe separate da \n, campi da |) ----------

fun serializeChartPoints(points: List<ChartPoint>): String =
    points.joinToString("\n") { p -> "${p.date}|${p.value?.toString() ?: ""}" }

fun parseChartPoints(raw: String?): List<ChartPoint> {
    if (raw.isNullOrBlank()) return emptyList()
    return raw.split("\n").mapNotNull { line ->
        val f = line.split("|")
        if (f.size < 2) return@mapNotNull null
        val day = parseIsoDay(f[0]) ?: return@mapNotNull null
        val rawValue = f[1].trim()
        if (rawValue.isEmpty()) return@mapNotNull ChartPoint(day.toString(), null)
        val v = rawValue.toDoubleOrNull() ?: return@mapNotNull null
        if (!v.isFinite()) return@mapNotNull null
        ChartPoint(day.toString(), v)
    }
}

// --- Stato schermata e operazioni dichiarate (passo 120) ---

/** Formato valore per la schermata: fino a 2 decimali, virgola italiana, senza zeri inutili. */
fun formatChartValue(v: Double): String {
    val s = String.format(java.util.Locale.ITALIAN, "%,.2f", v).replace(' ', '.')
    return s.trimEnd('0').trimEnd(',')
}

data class ChartsUiState(
    /** Punti dichiarati salvati, in ordine di inserimento. */
    val points: List<ChartPoint>,
    /** Periodo dichiarato richiesto (solo 7/30/90/365 ammessi dalla logica). */
    val periodDays: Int,
    /** Data finale dichiarata AAAA-MM-GG della finestra. */
    val endDate: String,
    /** Stato grafico calcolato dalla logica pura sui soli punti dichiarati. */
    val chart: ChartState,
    /** Fonti dati reali collegate a questa schermata: mai, per ora (dichiarato). */
    val sourcesConnected: Boolean = false,
    val savedMessage: String? = null,
) {
    val statusText: String get() = chart.statusText
}

/**
 * Stato schermata onesto: il grafico e' calcolato sui soli punti
 * dichiarati in questa schermata e salvati in locale; le fonti
 * reali (diario, pesi, misure) NON sono ancora collegate, quindi
 * nessun punto viene letto o presunto da altre sezioni.
 */
fun buildChartsUiState(
    points: List<ChartPoint>,
    periodDays: Int,
    endDate: String,
): ChartsUiState = ChartsUiState(
    points = points,
    periodDays = periodDays,
    endDate = endDate,
    chart = buildChartState(points, periodDays, endDate),
    sourcesConnected = false,
)

data class ChartPointResult(
    val points: List<ChartPoint>,
    /** true se un punto con la stessa data e' stato sostituito. */
    val replacedSameDay: Boolean,
    val reason: String?,
)

/** Aggiunge un punto dichiarato: data reale e valore finito o rifiuto dichiarato; stessa data = sostituzione dichiarata. Un valore null resta ammesso come giorno dichiarato senza dato. */
fun addChartPoint(points: List<ChartPoint>, point: ChartPoint): ChartPointResult {
    val day = parseIsoDay(point.date)
        ?: return ChartPointResult(points, false, "Data «${point.date}» non valida (serve AAAA-MM-GG, data di calendario reale): punto rifiutato")
    val v = point.value
    if (v != null && !v.isFinite()) {
        return ChartPointResult(points, false, "Valore non finito: punto rifiutato")
    }
    val replaced = points.any { parseIsoDay(it.date) == day }
    val rest = points.filterNot { parseIsoDay(it.date) == day }
    return ChartPointResult(rest + ChartPoint(day.toString(), v), replaced, null)
}

/** Rimuove il punto di una data dichiarata: data assente = rifiuto dichiarato. */
fun removeChartPoint(points: List<ChartPoint>, date: String): ChartPointResult {
    val day = parseIsoDay(date)
        ?: return ChartPointResult(points, false, "Data «$date» non valida: rimozione rifiutata")
    if (points.none { parseIsoDay(it.date) == day }) {
        return ChartPointResult(points, false, "Nessun punto dichiarato il $day: nulla da rimuovere")
    }
    return ChartPointResult(points.filterNot { parseIsoDay(it.date) == day }, false, null)
}

/** Periodo dichiarato valido solo tra 7/30/90/365; altro/null = non impostato (mai corretto in silenzio). */
fun parseChartPeriod(raw: String?): Int? {
    val v = raw?.trim()?.toIntOrNull() ?: return null
    return if (v in ChartPeriodsDays) v else null
}

/** Data finale dichiarata valida solo come data di calendario reale AAAA-MM-GG; altro/null = non impostata. */
fun parseChartEndDate(raw: String?): String? = parseIsoDay(raw)?.toString()

fun serializeChartSettings(periodDays: Int, endDate: String): String = "$periodDays|$endDate"

/** Impostazioni tolleranti: periodo/data invalidi ricadono sui default dichiarati del chiamante. */
fun parseChartSettings(raw: String?, defaultPeriodDays: Int, defaultEndDate: String): Pair<Int, String> {
    if (raw.isNullOrBlank()) return defaultPeriodDays to defaultEndDate
    val f = raw.split("|")
    val period = parseChartPeriod(f.getOrNull(0)) ?: defaultPeriodDays
    val end = parseChartEndDate(f.getOrNull(1)) ?: defaultEndDate
    return period to end
}

/** Archivio grezzo dei punti e delle impostazioni del grafico (in app: SharedPreferences; host: in memoria). */
interface ChartsStore {
    fun readPointsRaw(): String?
    fun writePointsRaw(raw: String)
    fun readSettingsRaw(): String?
    fun writeSettingsRaw(raw: String)
}

/** Salvataggio: persiste punti e impostazioni, ritorna lo stato col messaggio. */
fun persistChartsData(
    store: ChartsStore,
    points: List<ChartPoint>,
    periodDays: Int,
    endDate: String,
    message: String = "Dati grafici salvati su questo dispositivo",
): ChartsUiState {
    store.writePointsRaw(serializeChartPoints(points))
    store.writeSettingsRaw(serializeChartSettings(periodDays, endDate))
    return buildChartsUiState(points, periodDays, endDate).copy(savedMessage = message)
}
