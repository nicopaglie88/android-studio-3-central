import it.evoluzione.evo4.data.remote.DirectRefreshLogic
import it.evoluzione.evo4.data.remote.DirectRefreshState
import it.evoluzione.evo4.data.remote.DirectRefreshStatus
import it.evoluzione.evo4.evoluzione.DataSource
import it.evoluzione.evo4.ui.evoluzione.buildEvoluzioneState
import it.evoluzione.evo4.ui.evoluzione.sourceUpdateLine

private fun check(cond: Boolean, msg: String) { if (!cond) throw AssertionError("FAIL: $msg") }

fun main() {
    // Marche per canale dallo stesso giro diretto (lotto 977, scheda n. 32).
    val status = DirectRefreshStatus(
        state = DirectRefreshState.AGGIORNATO,
        ultimiPunti = mapOf("steps" to "2026-12-30T06:10:00Z", "sleep" to "2026-12-30T05:00:00Z"),
        zeppUltimaPesata = "2026-12-30T05:24:00Z",
        freschezzaElaborazione = "2026-12-30T06:12:00Z",
    )
    // Europe/Rome = UTC+1 a dicembre: Google = max(07:10, 07:12) = 07:12; Zepp = 06:24.
    check(DirectRefreshLogic.googleSourceTimeText(status) == "07:12") { "google: max tra ultimi_punti e freschezza" }
    check(DirectRefreshLogic.zeppSourceTimeText(status) == "06:24") { "zepp: ultima pesata" }
    // Il combinato storico (lotto 911) resta il massimo tra TUTTI i canali.
    check(DirectRefreshLogic.lastSourceTimeText(status) == "07:12") { "combinato invariato" }

    // Nessuna marca leggibile = nessun orario (mai inventato).
    val vuoto = DirectRefreshStatus(state = DirectRefreshState.AGGIORNATO)
    check(DirectRefreshLogic.googleSourceTimeText(vuoto) == null) { "google senza marca: null" }
    check(DirectRefreshLogic.zeppSourceTimeText(vuoto) == null) { "zepp senza marca: null" }
    val illeggibile = DirectRefreshStatus(
        state = DirectRefreshState.AGGIORNATO,
        ultimiPunti = mapOf("steps" to "non-un-istante"),
        zeppUltimaPesata = "ieri",
        freschezzaElaborazione = "",
    )
    check(DirectRefreshLogic.googleSourceTimeText(illeggibile) == null) { "google illeggibile: null" }
    check(DirectRefreshLogic.zeppSourceTimeText(illeggibile) == null) { "zepp illeggibile: null" }
    // Solo Zepp presente: Google resta null e viceversa (marche separate per canale).
    val soloZepp = DirectRefreshStatus(state = DirectRefreshState.AGGIORNATO, zeppUltimaPesata = "2026-12-30T05:24:00Z")
    check(DirectRefreshLogic.googleSourceTimeText(soloZepp) == null) { "solo zepp: google null" }
    check(DirectRefreshLogic.zeppSourceTimeText(soloZepp) == "06:24") { "solo zepp: zepp presente" }

    // Riga card: presente solo con marca.
    check(sourceUpdateLine("07:12") == "Ultimo aggiornamento: 07:12") { "riga orario card" }
    check(sourceUpdateLine(null) == null) { "senza marca nessuna riga" }

    // Builder: le marche vanno sulle righe dei canali giusti; Health
    // Connect resta senza orario (nessuna marca strutturata in app).
    val state = buildEvoluzioneState(emptyList(), null, 0, googleUpdateText = "07:12", zeppUpdateText = "06:24")
    val byLabel = state.rows.associateBy { it.label }
    check(byLabel[DataSource.GOOGLE_HEALTH.label]?.lastUpdateText == "07:12") { "riga Google Health con orario" }
    check(byLabel[DataSource.ZEPP_BILANCIA.label]?.lastUpdateText == "06:24") { "riga Zepp con orario" }
    check(byLabel[DataSource.HEALTH_CONNECT.label]?.lastUpdateText == null) { "riga Health Connect senza orario (residuo dichiarato)" }
    check(state.googleLastUpdateText == "07:12" && state.zeppLastUpdateText == "06:24") { "campi di stato per canale" }
    val senza = buildEvoluzioneState(emptyList(), null, 0)
    check(senza.rows.all { it.lastUpdateText == null }) { "senza giro diretto: nessun orario su nessuna card" }

    println("OrarioCanali977 OK: tasto e card con marche reali per canale, HC senza marca dichiarata")
}
