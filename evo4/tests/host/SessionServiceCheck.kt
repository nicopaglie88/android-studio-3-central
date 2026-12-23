import it.evoluzione.evo4.ui.sessioni.DetectionTick
import it.evoluzione.evo4.ui.sessioni.MonitorState
import it.evoluzione.evo4.ui.sessioni.SessionServiceLogic
import it.evoluzione.evo4.ui.sessioni.SessionServiceState

fun chk(cond: Boolean, msg: String) { if (!cond) throw AssertionError(msg) }

fun main() {
    // Comandi: START idempotente, STOP solo se attivo, sconosciuti rifiutati.
    var s = SessionServiceState()
    s = SessionServiceLogic.onCommand(s, SessionServiceLogic.ACTION_START, 100)
    chk(s.running && s.startedAtSec == 100L, "start")
    val s2 = SessionServiceLogic.onCommand(s, SessionServiceLogic.ACTION_START, 200)
    chk(s2.startedAtSec == 100L, "start idempotente: startedAt invariato")
    val s3 = SessionServiceLogic.onCommand(s2, "azione.sconosciuta", 300)
    chk(s3.running && s3.rejectedCommands == 1, "sconosciuta rifiutata e conteggiata, stato invariato")
    val s4 = SessionServiceLogic.onCommand(s3, SessionServiceLogic.ACTION_STOP, 400)
    chk(!s4.running, "stop")
    val s5 = SessionServiceLogic.onCommand(s4, SessionServiceLogic.ACTION_STOP, 500)
    chk(!s5.running && s5.rejectedCommands == 1, "stop a fermo = nessun cambio")
    val s6 = SessionServiceLogic.onCommand(s4, null, 600)
    chk(s6 == s4, "intent nullo non e' un comando")

    // Ripartenza dopo kill: solo se era attivo per scelta esplicita.
    chk(SessionServiceLogic.shouldRestartAfterKill(true), "restart se era attivo")
    chk(!SessionServiceLogic.shouldRestartAfterKill(false), "nessun restart se era fermo")

    // Notifica onesta dallo stato vero del monitoraggio.
    chk(SessionServiceLogic.notificationText(MonitorState()).contains("non attivo"), "testo notifica a fermo onesto")
    val running = MonitorState(running = true, ticks = listOf(DetectionTick(10, null, 90, 120)))
    chk(SessionServiceLogic.notificationText(running).contains("1 campioni"), "testo notifica con campioni veri")
    chk(SessionServiceLogic.notificationTitle().contains("monitoraggio"), "titolo")

    // Dichiarazioni manifest coerenti: tipo health + 3 permessi.
    chk(SessionServiceLogic.FOREGROUND_TYPE_NAME == "health", "tipo health come la sonda")
    chk(SessionServiceLogic.declaredPermissions().size == 3, "3 permessi dichiarati")
    chk(SessionServiceLogic.NOTIFICATION_ID > 0 && SessionServiceLogic.CHANNEL_ID.isNotBlank(), "id/canale")

    // Persistenza tollerante.
    val rt = SessionServiceLogic.parse(SessionServiceLogic.serialize(SessionServiceState(true, 42, 2)))
    chk(rt.first == SessionServiceState(true, 42, 2) && rt.second == 0, "round-trip")
    chk(SessionServiceLogic.parse("").second == 0, "vuoto = default senza rifiuto")
    chk(SessionServiceLogic.parse("x|1|0").second == 1, "corrotta rifiutata")
    chk(SessionServiceLogic.parse("1|abc|0").second == 1, "startedAt corrotto rifiutato")
    chk(SessionServiceLogic.parse("1||-1").second == 1, "rejected negativo rifiutato")

    println("SessionServiceCheck OK")
}
