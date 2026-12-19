import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.home.*
import java.time.LocalDate

/**
 * Verifica host sparkline Trend (SPEC-HOME §2.7): finestra 7 giorni, buchi non
 * interpolati, segmenti spezzati, soglia 3 giorni, direzione/delta reali.
 * Fixture ancorata alle pesate reali note: 2026-12-18 = 82,4 kg.
 */
fun main() {
    val end = LocalDate.parse("2026-12-18")
    // Pesate il 12, 14, 15, 18: buchi il 13, 16, 17 -> 3 segmenti (12) (14-15) (18)
    val spark = buildWeekSparkline(end, listOf(
        "2026-12-10" to 84.0, // fuori finestra: ignorata
        "2026-12-12" to 83.2, "2026-12-14" to 82.9, "2026-12-15" to 83.0, "2026-12-18" to 82.4,
        "2026-12-19" to 81.0, // futura rispetto a end: ignorata
    ))
    check(spark.slots.size == 7 && spark.slots.first().date == "2026-12-12" && spark.slots.last().date == "2026-12-18") { "finestra 7g: ${spark.slots}" }
    check(spark.daysWithWeight == 4 && spark.available) { "4 giorni con pesata: $spark" }
    check(spark.slots.map { it.kg } == listOf(83.2, null, 82.9, 83.0, null, null, 82.4)) { "buchi null, niente interpolazione: ${spark.slots}" }
    check(spark.segments == listOf(listOf(0), listOf(2, 3), listOf(6))) { "segmenti spezzati ai buchi: ${spark.segments}" }
    check(spark.deltaKg != null && kotlin.math.abs(spark.deltaKg!! - (-0.8)) < 1e-9 && spark.direction == "↓") { "delta -0,8 ↓: ${spark.deltaKg} ${spark.direction}" }
    check(spark.normalizedY[6] == 0.0 && spark.normalizedY[0] == 1.0 && spark.normalizedY[1] == null) { "normalizzazione min/max: ${spark.normalizedY}" }

    // Meno di 3 giorni con pesata -> non disponibile (SPEC: trend dopo 3 giorni)
    val few = buildWeekSparkline(end, listOf("2026-12-17" to 82.5, "2026-12-18" to 82.4))
    check(!few.available && few.daysWithWeight == 2) { "soglia 3 giorni: $few" }

    // Pesi uguali: linea piatta centrale, direzione →
    val flat = buildWeekSparkline(end, listOf("2026-12-12" to 82.4, "2026-12-15" to 82.4, "2026-12-18" to 82.4))
    check(flat.normalizedY.filterNotNull().all { it == 0.5 } && flat.direction == "→") { "piatto: $flat" }

    // Doppia pesata stesso giorno: vince l'ultima
    val dup = buildWeekSparkline(end, listOf("2026-12-18" to 83.0, "2026-12-18" to 82.4))
    check(dup.slots.last().kg == 82.4) { "ultima del giorno vince: ${dup.slots.last()}" }

    // Integrazione assemblatore: summary con peso ↓ e sparkline agganciata
    fun snap(date: String, vararg v: Pair<String, Double>) = DaySnapshot.from(
        v.map { DailyValueRecord(it.first, date, it.second, null, "health_connect") }, date)
    val today = snap("2026-12-18", "steps" to 24110.0, "total_calories_kcal" to 2270.0, "weight_kg" to 82.4)
    val st = assembleHome(HomeWeekInput(today, DayDiary("2026-12-18", emptyList()), listOf(today), emptyMap(),
        listOf("2026-12-12" to 83.2, "2026-12-14" to 82.9, "2026-12-15" to 83.0, "2026-12-18" to 82.4),
        hasAnyPlan = true, inProgressWorkout = null, sync = SyncStripState(SyncKind.NOT_CONNECTED, "x")))
    val trend = st.trend as TrendState.Ready
    check(trend.sparkline != null && trend.summary.contains("peso ↓ 0,8 kg")) { "assemblatore+sparkline: ${trend.summary}" }
    check(trend.weights == listOf(83.2, null, 82.9, 83.0, null, null, 82.4)) { "weights allineati 7g: ${trend.weights}" }

    println("TrendSparklineCheck OK: finestra 7g al 2026-12-18, buchi null senza interpolazione, segmenti [0][2,3][6], delta -0,8 kg ↓, soglia 3 giorni, piatto →, doppia pesata ultima vince, assemblatore con summary peso ↓ 0,8 kg")
}
