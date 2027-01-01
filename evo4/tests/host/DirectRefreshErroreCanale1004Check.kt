import it.evoluzione.evo4.data.remote.DirectRefreshLogic
import it.evoluzione.evo4.data.remote.DirectRefreshState

private fun check(cond: Boolean, msg: String) { if (!cond) throw AssertionError("FAIL: $msg") }

fun main() {
    // Caso reale della fuga (riprova 1206, E129): la fetta di
    // elaborazione del giro diretto muore sul limite di sottorichieste
    // del Worker; la risposta vera (sonda VM 2027-01-01, autenticazione
    // di test del canale) e' HTTP 502 con corpo errore esplicito.
    val body502 = """{"ok":false,"error":"Too many subrequests by single Worker invocation. To configure this limit, refer to https://developers.cloudflare.com/workers/wrangler/configuration/#limits"}"""
    val st502 = DirectRefreshLogic.parseResponse(502, body502)
    check(st502.state == DirectRefreshState.ERRORE_CANALE) { "502 con corpo errore = ERRORE_CANALE, non UNKNOWN" }
    check(st502.erroreCanale != null && st502.erroreCanale!!.contains("Too many subrequests")) { "causa del Worker conservata" }
    val testo502 = DirectRefreshLogic.statusText(st502)
    check(!testo502.contains("non riconosciuta")) { "mai piu' «non riconosciuta» per un errore del canale" }
    check(testo502.contains("502")) { "codice HTTP dichiarato nel testo" }
    check(testo502.contains("sottorichieste")) { "causa tradotta: limite di sottorichieste" }
    check(testo502.contains("nessun aggiornamento dichiarato")) { "esito onesto: nessun aggiornamento dichiarato" }
    // Nessuna marca da un corpo errore: mai un'ora inventata.
    check(DirectRefreshLogic.lastSourceTimeText(st502) == null) { "nessuna marca da errore canale" }

    // 5xx senza corpo errore leggibile: resta errore del canale col codice.
    val st503 = DirectRefreshLogic.parseResponse(503, null)
    check(st503.state == DirectRefreshState.ERRORE_CANALE) { "503 senza corpo = ERRORE_CANALE" }
    check(DirectRefreshLogic.statusText(st503).contains("503")) { "codice 503 nel testo" }

    // Invarianti di classificazione preesistenti.
    check(DirectRefreshLogic.parseResponse(401, body502).state == DirectRefreshState.ERRORE_AUTH) { "401 resta ERRORE_AUTH" }
    val ignoto = DirectRefreshLogic.parseResponse(200, """{"stato":"boh"}""")
    check(ignoto.state == DirectRefreshState.UNKNOWN) { "2xx con stato fuori insieme resta UNKNOWN" }
    check(DirectRefreshLogic.statusText(ignoto).contains("non riconosciuta")) { "UNKNOWN conserva il suo testo" }
    val okFinale = DirectRefreshLogic.parseResponse(200, """{"stato":"aggiornato","punti":12621}""")
    check(okFinale.state == DirectRefreshState.AGGIORNATO) { "finale aggiornato invariato" }
    val inCorso = DirectRefreshLogic.parseResponse(200, """{"stato":"in_corso","fase":"elaborazione"}""")
    check(inCorso.state == DirectRefreshState.IN_CORSO) { "in_corso invariato" }
    // L'errore del canale e' terminale per il polling: non si richiama.
    check(!DirectRefreshLogic.shouldPollAgain(st502.state)) { "ERRORE_CANALE terminale: niente polling infinito" }

    println("DirectRefreshErroreCanale1004 OK: errore del canale distinto, causa e codice dichiarati, invarianti di classificazione intatti")
}
