import it.evoluzione.evo4.ui.sessioni.*

fun ck(cond: Boolean, msg: String) { if (!cond) throw AssertionError(msg) }

fun main() {
    var st = ManualControlState()
    // stop senza attiva: rifiutato
    ck(stopManual(st, 1000).reason != null, "stop senza attiva rifiutato")
    // avvio, doppio avvio rifiutato
    val r1 = startManual(st, ManualSessionType.PESI, 3600); ck(r1.reason == null && r1.state.isActive, "avvio PESI")
    st = r1.state
    ck(startManual(st, ManualSessionType.CARDIO, 3700).reason != null, "doppio avvio rifiutato")
    // stop senza automatica nota: NON_RILEVATA dichiarata, una sola sessione
    val hr = (0..36).map { (3600L + it * 100) to 125 }
    val r2 = stopManual(st, 7200, emptyList(), hr)
    ck(r2.reason == null && r2.closedNow != null, "stop chiude")
    ck(r2.closedNow!!.verdict == MatchVerdict.NON_RILEVATA, "non rilevata dichiarata: ${r2.closedNow!!.verdict}")
    ck(r2.closedNow!!.effort.avgHr == 125, "analisi sforzo stessa funzione: ${r2.closedNow!!.effort.avgHr}")
    ck(!r2.state.isActive && r2.state.closed.size == 1, "registro 1 sessione")
    // stop con automatica combaciante: COMBACIA
    var st2 = startManual(ManualControlState(), ManualSessionType.CAMMINATA, 10).state
    val auto = DetectedSession(DetectedSessionType.CAMMINATA, 10, 1810, setOf("MOVIMENTO"), 100, 800.0,
        EffortAnalysis(0, null, null, listOf(0.0, 0.0, 0.0, 0.0), 0.0), Congruence.CONGRUENTE, "ok")
    val r3 = stopManual(st2, 1810, listOf(auto))
    ck(r3.closedNow!!.verdict == MatchVerdict.COMBACIA, "combacio via controllo: ${r3.closedNow!!.verdict}")
    // persistenza round-trip + tolleranza
    val ser = serializeManualControl(r3.state)
    val back = parseManualControl(ser)
    ck(back.closed.size == 1 && back.closed[0].verdict == MatchVerdict.COMBACIA, "round-trip: $ser")
    ck((back.closed[0].coverage * 100).toInt() == 100, "copertura round-trip")
    val junk = parseManualControl("X|bad\nM|PESI|0|600|COMBACIA|1000|MANUALE+AUTOMATICA\nA|CARDIO|50")
    ck(junk.closed.size == 1 && junk.isActive && junk.rejectedLines == 1, "tolleranza: $junk")
    // vista rilevamenti: monitoraggio non collegato dichiarato
    val view = buildSessionsView(null, back.closed, monitoringConnected = false)
    ck(view.monitoringNote.contains("NON ancora collegato"), "nota onesta monitoraggio")
    ck(view.manualRows.size == 1 && view.manualRows[0].contains("combacia"), "riga manuale: ${view.manualRows}")
    val det = runDetection(listOf(DetectionTick(0, MovementKind.WALKING, 100), DetectionTick(60, MovementKind.WALKING, 100), DetectionTick(400, null, null)))
    val view2 = buildSessionsView(det, emptyList(), monitoringConnected = false)
    ck(view2.discardedRows.size == 1 && view2.discardedRows[0].contains("scartato"), "riga scartato: ${view2.discardedRows}")
    ck(buildSessionsView(null, emptyList(), false).emptyText != null, "vuoto dichiarato")
    println("ManualSessionControlCheck OK")
}
