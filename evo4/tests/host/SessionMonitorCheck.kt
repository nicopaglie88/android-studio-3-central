import it.evoluzione.evo4.ui.sessioni.DetectionTick
import it.evoluzione.evo4.ui.sessioni.MonitorState
import it.evoluzione.evo4.ui.sessioni.SessionMonitorLogic

fun ckm(cond: Boolean, msg: String) { if (!cond) throw AssertionError(msg) }

fun main() {
    // Cadenza su 2 min: 100 passi in 60 s = 100/min; finestra troppo corta = null
    val steps = listOf(0L to 1000L, 30L to 1050L, 60L to 1100L)
    ckm(SessionMonitorLogic.cadencePerMin(steps, 60) == 100, "cadenza 100")
    ckm(SessionMonitorLogic.cadencePerMin(listOf(0L to 1000L), 10) == null, "troppo pochi campioni")
    ckm(SessionMonitorLogic.cadencePerMin(listOf(0L to 1000L, 10L to 1010L), 10) == null, "arco <30 s")
    ckm(SessionMonitorLogic.cadencePerMin(listOf(0L to 5000L, 60L to 10L), 60) == null, "reset contatore = null")

    // Tick ignorati da fermo; da attivo alimentano il motore
    var st = MonitorState()
    st = SessionMonitorLogic.onTick(st, DetectionTick(0, cadencePerMin = 100))
    ckm(st.ticks.isEmpty(), "tick da fermo ignorato")
    st = SessionMonitorLogic.start(st, 0)
    ckm(st.running && st.startedAtSec == 0L, "avvio dichiarato")
    // camminata: cadenza 100 ogni 30 s per 12 min -> una sessione CAMMINATA
    for (t in 0..1440 step 30) {
        st = SessionMonitorLogic.onTick(st, DetectionTick(t.toLong(), cadencePerMin = 100, hrBpm = 80))
    }
    val res = st.result
    ckm(res.sessions.size == 1 && res.sessions[0].durationSec >= 300, "sessione dal monitoraggio: $res")
    ckm(SessionMonitorLogic.statusText(st).contains("Monitoraggio attivo"), "stato attivo onesto")
    st = SessionMonitorLogic.stop(st)
    ckm(SessionMonitorLogic.statusText(st).startsWith("Monitoraggio non attivo"), "stato fermo onesto")

    // Persistenza tollerante: round-trip esatto + 1 riga corrotta conteggiata
    val ticks = listOf(DetectionTick(10, null, 90, 80), DetectionTick(40, null, null, null))
    val text = SessionMonitorLogic.serializeTicks(ticks)
    val (back, rejected) = SessionMonitorLogic.parseTicks(text + "\nriga|rotta")
    ckm(back == ticks && rejected == 1, "round-trip + corrotta: $back $rejected")
    val (empty, rej0) = SessionMonitorLogic.parseTicks("")
    ckm(empty.isEmpty() && rej0 == 0, "vuoto pulito")

    println("SessionMonitorCheck OK")
}
