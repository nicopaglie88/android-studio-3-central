import it.evoluzione.evo4.ui.sessioni.*

/** Passo 411 (A, fronte 7): base FC a riposo reale per l'analisi sforzo. */
fun main() {
    val today = "2026-12-23"
    fun days(n: Int, bpm: Double, endExclusive: String = today): List<Pair<String, Double>> {
        val end = java.time.LocalDate.parse(endExclusive)
        return (1..n).map { end.minusDays(it.toLong()).toString() to bpm }
    }
    // 7 giorni a 60 -> base 60
    check(RestingHrBaseLogic.baseFromDailyValues(days(7, 60.0), today) == 60) { "base da 7 giorni" }
    // 6 giorni = non calcolabile
    check(RestingHrBaseLogic.baseFromDailyValues(days(6, 60.0), today) == null) { "6 giorni = null" }
    // il giorno stesso e' escluso: 6 giorni prima + oggi a 200 (fuori banda comunque) e oggi a 90 plausibile
    val withToday = days(6, 60.0) + (today to 90.0)
    check(RestingHrBaseLogic.baseFromDailyValues(withToday, today) == null) { "giorno stesso escluso dal conteggio" }
    // fuori banda scartati: 7 giorni di cui 2 a 200/10 -> restano 5 = null
    val mixed = days(5, 60.0) + listOf("2026-12-20" to 200.0, "2026-12-19" to 10.0)
    check(RestingHrBaseLogic.baseFromDailyValues(mixed, today) == null) { "fuori banda scartati" }
    // fuori finestra (>28 giorni prima) non conta
    val old = days(7, 60.0) + ("2026-10-01" to 50.0)
    check(RestingHrBaseLogic.baseFromDailyValues(old, today) == 60) { "fuori finestra ignorato" }
    // duplicati stesso giorno = media del giorno, un solo voto: 6 giorni a 60 + 1 giorno con 50 e 70 (media 60)
    val dup = days(6, 60.0) + listOf("2026-12-16" to 50.0, "2026-12-16" to 70.0)
    check(RestingHrBaseLogic.baseFromDailyValues(dup, today) == 60) { "duplicati = media giornaliera" }
    // media e arrotondamento: 7 giorni, sei a 60 e uno a 67 -> media 61
    val avg = days(6, 60.0) + ("2026-12-16" to 67.0)
    check(RestingHrBaseLogic.baseFromDailyValues(avg, today) == 61) { "media arrotondata" }
    // date illeggibili scartate senza eccezioni
    check(RestingHrBaseLogic.baseFromDailyValues(days(7, 60.0) + ("non-una-data" to 55.0), today) == 60) { "data illeggibile scartata" }
    check(RestingHrBaseLogic.baseFromDailyValues(days(7, 60.0), "xx") == null) { "data sessione illeggibile = null" }
    // MonitorState: la base arriva al motore (sessione automatica con sforzo)
    val ticks = (0 until 40).map { i ->
        DetectionTick(atSec = 1_000L + i * 30L, movement = MovementKind.WALKING, cadencePerMin = 100, hrBpm = 130)
    }
    val withBase = MonitorState(running = true, ticks = ticks, restingHrBaseBpm = 58)
    check(withBase.result.sessions.isNotEmpty()) { "sessione automatica attesa" }
    check(withBase.result.sessions.first().effort.restingHrBaseBpm == 58) { "base nello sforzo automatico" }
    check(effortSummaryText(withBase.result.sessions.first().effort).contains("FC riposo base 58")) { "base nel testo sforzo" }
    val noBase = MonitorState(running = true, ticks = ticks)
    check(noBase.result.sessions.first().effort.restingHrBaseBpm == null) { "senza base = null dichiarato" }
    // stopManual: la base arriva alla fusione manuale
    val st = startManual(ManualControlState(), ManualSessionType.PESI, 1_000L).state
    val hr = (0 until 40).map { (1_000L + it * 30L) to 130 }
    val closed = stopManual(st, 2_200L, emptyList(), hr, restingHrBaseBpm = 58)
    check(closed.closedNow?.effort?.restingHrBaseBpm == 58) { "base nello sforzo manuale" }
    val closedNoBase = stopManual(st, 2_200L, emptyList(), hr)
    check(closedNoBase.closedNow?.effort?.restingHrBaseBpm == null) { "manuale senza base = null" }
    println("RestingBase411Check OK")
}
