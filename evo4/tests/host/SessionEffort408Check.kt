import it.evoluzione.evo4.ui.sessioni.*

fun check408(cond: Boolean, msg: String) { if (!cond) throw AssertionError(msg) }

fun main() {
    val hr = (0..30).map { (it * 30L) to 130 }
    // Respiro: 4 campioni su 90 s -> media dichiarata.
    val breath = listOf(0L to 14.0, 30L to 16.0, 60L to 15.0, 90L to 15.0)
    val e1 = effortAnalysis(hr, breath, restingHrBaseBpm = 58)
    check408(e1.avgBreathPerMin == 15.0, "respiro medio 15.0: ${e1.avgBreathPerMin}")
    check408(e1.restingHrBaseBpm == 58, "base FC riposo conservata")
    val txt = effortSummaryText(e1)
    check408("respiro medio 15,0/min" in txt, "testo respiro dichiarato: $txt")
    check408("FC riposo base 58 bpm" in txt, "testo base dichiarato: $txt")

    // Respiro: 2 soli campioni -> n.d. dichiarato, mai stimato.
    val e2 = effortAnalysis(hr, listOf(0L to 14.0, 30L to 16.0))
    check408(e2.avgBreathPerMin == null, "pochi campioni: respiro null")
    check408("respiro n.d." in effortSummaryText(e2), "testo n.d.: ${effortSummaryText(e2)}")
    check408("FC riposo base" !in effortSummaryText(e2), "base assente non dichiarata")

    // Respiro: 3 campioni ma arco < 60 s -> n.d.
    val e3 = effortAnalysis(hr, listOf(0L to 14.0, 20L to 15.0, 40L to 16.0))
    check408(e3.avgBreathPerMin == null, "arco corto: respiro null")

    // Nessun campione HR: sforzo n.d. intero.
    check408("sforzo n.d." in effortSummaryText(effortAnalysis(emptyList(), breath)), "sforzo n.d. senza HR")

    // Via runDetection: i tick con respiro alimentano la sessione SFORZO.
    val ticks = mutableListOf<DetectionTick>()
    var t = 0L
    while (t <= 900) { ticks += DetectionTick(t, null, cadencePerMin = 5, hrBpm = 125, breathPerMin = 16.0); t += 20 }
    ticks += DetectionTick(1300, null, null)
    val r = runDetection(ticks, restingHrBaseBpm = 60)
    check408(r.sessions.size == 1, "sessione dai tick: ${r.sessions.size}")
    check408(r.sessions[0].effort.avgBreathPerMin == 16.0, "respiro sessione: ${r.sessions[0].effort.avgBreathPerMin}")
    check408(r.sessions[0].effort.restingHrBaseBpm == 60, "base sessione")

    // Vista Rilevamenti: la riga sessione porta l'analisi sforzo.
    val view = buildSessionsView(r, emptyList(), monitoringConnected = true, monitoringRunning = true)
    check408(view.autoRows.size == 1 && "respiro medio 16,0/min" in view.autoRows[0], "riga vista con respiro: ${view.autoRows}")

    println("SessionEffort408Check OK")
}
