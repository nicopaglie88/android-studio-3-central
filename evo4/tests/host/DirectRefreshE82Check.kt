import it.evoluzione.evo4.data.remote.DirectRefreshLogic
import it.evoluzione.evo4.data.remote.DirectRefreshState

/** Lotto 893 (E82): «ultimo dato alla fonte» dalla risposta /aggiorna-ora — valori veri riportati dalla chat 2 (2026-12-29). */
fun main() {
    val body = """{"stato":"aggiornato","fase":"fatto","tipi_fatti":11,"tipi_totali":11,"punti":7234,"durata_ms":16000,"ultimi_punti":{"heart-rate":"2026-12-28T11:26:50Z","steps":"2026-12-28T18:58:18Z","sleep":"2026-12-27T21:59:00Z"},"zepp":{"ultima_pesata":"2026-12-26T08:03:07Z"},"freschezza_elaborazione":"2026-12-29T07:30:00Z"}"""
    val s = DirectRefreshLogic.parseResponse(200, body)
    check(s.state == DirectRefreshState.AGGIORNATO) { "stato: ${s.state}" }
    check(s.ultimiPunti.size == 3 && s.ultimiPunti["steps"] == "2026-12-28T18:58:18Z") { "ultimiPunti: ${s.ultimiPunti}" }
    check(s.zeppUltimaPesata == "2026-12-26T08:03:07Z") { "zepp: ${s.zeppUltimaPesata}" }
    check(DirectRefreshLogic.latestSourceInstant(s.ultimiPunti).toString() == "2026-12-28T18:58:18Z") { "latest = steps" }
    val line = DirectRefreshLogic.sourceFreshnessLine(s) ?: error("riga freschezza assente")
    check(line.contains("ultimo dato alla fonte Google: 28/12 19:58")) { "riga Google (Rome +1): $line" }
    check(line.contains("ultima pesata nella nuvola Zepp: 26/12 09:03")) { "riga Zepp: $line" }
    check(line.contains("elaborazione aggiornata alle 29/12 08:30")) { "riga elaborazione: $line" }
    check(DirectRefreshLogic.statusText(s).contains("Freschezza alla fonte")) { "statusText porta la riga" }

    // Campi assenti: nessuna riga, stato invariato.
    val plain = DirectRefreshLogic.parseResponse(200, """{"stato":"aggiornato","punti":10}""")
    check(plain.ultimiPunti.isEmpty() && plain.zeppUltimaPesata == null) { "campi assenti onesti" }
    check(DirectRefreshLogic.sourceFreshnessLine(plain) == null) { "nessuna riga senza dati" }
    check(!DirectRefreshLogic.statusText(plain).contains("Freschezza")) { "statusText senza riga" }

    // Malformati: mai un'ora inventata.
    val bad = DirectRefreshLogic.parseResponse(200, """{"stato":"aggiornato_parziale","ultimi_punti":{"steps":"non-una-data"},"zepp":{"ultima_pesata":""}}""")
    check(bad.state == DirectRefreshState.AGGIORNATO_PARZIALE) { "parziale: ${bad.state}" }
    check(DirectRefreshLogic.sourceFreshnessLine(bad) == null) { "malformati -> nessuna riga: ${DirectRefreshLogic.sourceFreshnessLine(bad)}" }
    println("DirectRefreshE82Check OK: ultimi_punti/zepp/freschezza parsati, ultimo Google 28/12 19:58, Zepp 26/12 09:03, assenti/malformati senza riga")
}
