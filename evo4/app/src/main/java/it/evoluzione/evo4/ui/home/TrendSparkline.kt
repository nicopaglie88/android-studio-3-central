package it.evoluzione.evo4.ui.home

import java.time.LocalDate
import kotlin.math.abs

/**
 * Sparkline Trend 7 giorni — logica pura (SPEC-HOME §2.7), nessuna dipendenza
 * Compose/Vico: verificabile su host e riutilizzabile dal renderer.
 *
 * Regole:
 * - finestra = 7 giorni che finiscono a [endDate] inclusa, uno slot per giorno;
 * - un giorno senza pesata è un BUCO (slot null): la linea non lo interpola
 *   e non lo collega al giorno successivo — i segmenti si spezzano ai buchi;
 * - pesate fuori finestra ignorate; se un giorno ha più pesate vince l'ultima
 *   della lista (lo storico è crescente per data);
 * - il trend è disponibile solo con >= 3 giorni con pesata nella finestra;
 * - normalizzazione y in [0,1]: 1 = peso massimo della finestra, 0 = minimo;
 *   pesi tutti uguali -> 0,5 (linea piatta centrale, mai divisione per zero).
 */
data class SparkSlot(val date: String, val kg: Double?)

data class WeekSparkline(
    val slots: List<SparkSlot>,
    /** Indici contigui non-null: ogni segmento è una polilinea separata. */
    val segments: List<List<Int>>,
    /** y normalizzata per slot (null dove buco). */
    val normalizedY: List<Double?>,
    val daysWithWeight: Int,
    /** Ultima pesata − prima pesata della finestra; null se < 2 pesate. */
    val deltaKg: Double?,
    /** "↓", "↑" o "→" da deltaKg (soglia 0,05 kg); null se deltaKg null. */
    val direction: String?,
) {
    val available: Boolean get() = daysWithWeight >= 3
}

fun buildWeekSparkline(endDate: LocalDate, weightHistory: List<Pair<String, Double>>): WeekSparkline {
    val start = endDate.minusDays(6)
    val byDate = LinkedHashMap<String, Double>()
    for ((dateIso, kg) in weightHistory) {
        val d = runCatching { LocalDate.parse(dateIso) }.getOrNull() ?: continue
        if (d.isBefore(start) || d.isAfter(endDate)) continue
        byDate[dateIso] = kg // ultima della lista vince
    }
    val slots = (0..6).map { i ->
        val d = start.plusDays(i.toLong())
        SparkSlot(d.toString(), byDate[d.toString()])
    }
    val present = slots.mapNotNull { it.kg }
    val min = present.minOrNull(); val max = present.maxOrNull()
    val normalizedY = slots.map { s ->
        val kg = s.kg ?: return@map null
        if (min == null || max == null || abs(max - min) < 1e-9) 0.5 else (kg - min) / (max - min)
    }
    val segments = mutableListOf<List<Int>>()
    var run = mutableListOf<Int>()
    slots.forEachIndexed { i, s ->
        if (s.kg != null) run.add(i) else if (run.isNotEmpty()) { segments.add(run); run = mutableListOf() }
    }
    if (run.isNotEmpty()) segments.add(run)
    val delta = if (present.size >= 2) present.last() - present.first() else null
    val direction = delta?.let { if (it < -0.05) "↓" else if (it > 0.05) "↑" else "→" }
    return WeekSparkline(slots, segments, normalizedY, present.size, delta, direction)
}
