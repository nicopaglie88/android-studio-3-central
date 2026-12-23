import it.evoluzione.evo4.ui.sessioni.*

fun ckw(cond: Boolean, msg: String) { if (!cond) throw AssertionError(msg) }

fun main() {
    // Registro tick di una camminata reale simulata (cadenza 100, HR 80)
    var st = MonitorState()
    st = SessionMonitorLogic.start(st, 0)
    for (t in 0..1440 step 30) {
        st = SessionMonitorLogic.onTick(st, DetectionTick(t.toLong(), cadencePerMin = 100, hrBpm = 80))
    }
    val result = st.result
    ckw(result.sessions.size == 1, "automatica dal monitoraggio: $result")

    // hrSamplesIn: solo campioni HR nella finestra, mai fuori
    val hr = SessionMonitorLogic.hrSamplesIn(st.ticks, 0, 600)
    ckw(hr.size == 21 && hr.all { it.second == 80 }, "hr in finestra: ${hr.size}")
    ckw(SessionMonitorLogic.hrSamplesIn(st.ticks, 5000, 6000).isEmpty(), "hr fuori finestra vuoti")
    val noHr = listOf(DetectionTick(10, cadencePerMin = 90))
    ckw(SessionMonitorLogic.hrSamplesIn(noHr, 0, 100).isEmpty(), "tick senza HR = nessun campione")

    // Vista collegata: nota e righe automatiche vere, testo vuoto onesto
    val view = buildSessionsView(result, emptyList(), monitoringConnected = true)
    ckw(view.monitoringConnected && view.monitoringNote.contains("collegato"), "vista collegata")
    ckw(view.autoRows.size == 1 && view.emptyText == null, "riga automatica visibile")
    val viewEmpty = buildSessionsView(DetectionResult(emptyList(), emptyList()), emptyList(), monitoringConnected = true)
    ckw(viewEmpty.emptyText?.contains("avvia il monitoraggio") == true, "vuoto collegato onesto: ${viewEmpty.emptyText}")

    // Stop manuale con automatiche REALI del monitoraggio: combacio, una sola sessione
    var ctrl = ManualControlState()
    ctrl = startManual(ctrl, ManualSessionType.CAMMINATA, 30).state
    val stopped = stopManual(ctrl, 750, result.sessions, SessionMonitorLogic.hrSamplesIn(st.ticks, 30, 750))
    ckw(stopped.reason == null && stopped.closedNow != null, "stop riuscito: ${stopped.reason}")
    ckw(stopped.closedNow!!.verdict == MatchVerdict.COMBACIA, "combacio reale: ${stopped.closedNow}")
    ckw(stopped.closedNow!!.sources.containsAll(setOf("MANUALE", "AUTOMATICA")), "due riscontri")

    // Senza monitoraggio (nessuna automatica nota): resta NON_RILEVATA dichiarata
    var ctrl2 = ManualControlState()
    ctrl2 = startManual(ctrl2, ManualSessionType.PESI, 30).state
    val stopped2 = stopManual(ctrl2, 630)
    ckw(stopped2.closedNow!!.verdict == MatchVerdict.NON_RILEVATA, "senza monitor = NON_RILEVATA")

    println("SessionMonitorWiringCheck OK")
}
