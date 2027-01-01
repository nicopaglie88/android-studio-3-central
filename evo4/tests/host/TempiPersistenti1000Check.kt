import it.evoluzione.evo4.data.remote.DirectRefreshLogic
import it.evoluzione.evo4.data.remote.DirectRefreshState

private fun check(cond: Boolean, msg: String) { if (!cond) throw AssertionError("FAIL: $msg") }

fun main() {
    // Caso reale giro 303 (E129): freschezza_elaborazione come OGGETTO
    // {at, fonte, giorni} nella risposta finale del Worker.
    val bodyOggetto = """{"stato":"aggiornato","punti":12621,"durata_ms":25000,""" +
        """"ultimi_punti":{"heart-rate":"2027-01-01T06:57:16Z"},""" +
        """"zepp":{"ultima_pesata":"2027-01-01T06:24:00Z"},""" +
        """"freschezza_elaborazione":{"at":"2027-01-01T06:58:00Z","fonte":"periodico","giorni":2}}"""
    val st = DirectRefreshLogic.parseResponse(200, bodyOggetto)
    check(st.state == DirectRefreshState.AGGIORNATO) { "stato finale" }
    check(st.freschezzaElaborazione == "2027-01-01T06:58:00Z") { "freschezza oggetto: campo at letto" }
    // Europe/Rome = UTC+1: combinato = max(07:57, 07:58, 07:24) = 07:58; Google = max(07:57, 07:58).
    check(DirectRefreshLogic.lastSourceTimeText(st) == "07:58") { "combinato usa la freschezza oggetto" }
    check(DirectRefreshLogic.googleSourceTimeText(st) == "07:58") { "google usa la freschezza oggetto" }
    check(DirectRefreshLogic.zeppSourceTimeText(st) == "07:24") { "zepp invariato" }

    // Forma storica stringa: invariata.
    val bodyStringa = """{"stato":"aggiornato","freschezza_elaborazione":"2026-12-30T06:12:00Z"}"""
    check(DirectRefreshLogic.parseResponse(200, bodyStringa).freschezzaElaborazione == "2026-12-30T06:12:00Z") { "forma stringa retrocompatibile" }
    // Oggetto senza at leggibile = null, mai inventato.
    val bodySenzaAt = """{"stato":"aggiornato","freschezza_elaborazione":{"fonte":"periodico"}}"""
    check(DirectRefreshLogic.parseResponse(200, bodySenzaAt).freschezzaElaborazione == null) { "oggetto senza at: null" }

    // Record persistente delle marche (lotto 1000): roundtrip e onesta'.
    val rec = DirectRefreshLogic.marksRecord("07:58", "07:58", "07:24")
    check(rec != null) { "record con marche presente" }
    val parsed = DirectRefreshLogic.parseMarksRecord(rec)
    check(parsed != null && parsed.combined == "07:58" && parsed.google == "07:58" && parsed.zepp == "07:24") { "roundtrip record completo" }
    val soloGoogle = DirectRefreshLogic.parseMarksRecord(DirectRefreshLogic.marksRecord(null, "07:12", null))
    check(soloGoogle != null && soloGoogle.combined == null && soloGoogle.google == "07:12" && soloGoogle.zepp == null) { "roundtrip parziale: assenze restano assenze" }
    check(DirectRefreshLogic.marksRecord(null, null, null) == null) { "nessuna marca: nessun record" }
    check(DirectRefreshLogic.parseMarksRecord(null) == null) { "record assente: null" }
    check(DirectRefreshLogic.parseMarksRecord("25:99|x|07:24") == null) { "record guasto: scartato, mai mostrato" }
    check(DirectRefreshLogic.parseMarksRecord("07:58") == null) { "record tronco: scartato" }

    println("TempiPersistenti1000 OK: freschezza oggetto parsata e marche persistenti con roundtrip onesto")
}
