import it.evoluzione.evo4.data.remote.MealDelegateLogic
import it.evoluzione.evo4.data.remote.MealDelegateState

private fun check(cond: Boolean, msg: String) { if (!cond) throw AssertionError("FAIL: $msg") }

fun main() {
    // Classe del difetto E130 (fratello di E129/lotto 1004, metodo K):
    // un non-2xx del canale /diario/delega con corpo errore esplicito
    // veniva classificato UNKNOWN «risposta non riconosciuta».
    // Corpo errore reale osservato sul canale (sonda giro 321).
    val body502 = """{"ok":false,"error":"Too many subrequests by single Worker invocation. To configure this limit, refer to https://developers.cloudflare.com/workers/wrangler/configuration/#limits"}"""
    val st502 = MealDelegateLogic.parseStatus(502, body502)
    check(st502.state == MealDelegateState.ERRORE_CANALE) { "502 con corpo errore = ERRORE_CANALE, non UNKNOWN" }
    check(st502.httpErrore == 502) { "codice HTTP conservato" }
    check(st502.erroreCanale != null && st502.erroreCanale!!.contains("Too many subrequests")) { "causa del Worker conservata" }
    check(MealDelegateLogic.parseResponse(502, body502) == MealDelegateState.ERRORE_CANALE) { "parseResponse coerente con parseStatus" }
    val testo502 = MealDelegateLogic.statusText(st502)
    check(!testo502.contains("non riconosciuta")) { "mai piu' «non riconosciuta» per un errore del canale" }
    check(testo502.contains("502")) { "codice HTTP dichiarato nel testo" }
    check(testo502.contains("sottorichieste")) { "causa tradotta: limite di sottorichieste" }
    check(testo502.contains("NON collegata")) { "esito onesto: delega NON collegata" }

    // 5xx senza corpo errore leggibile: errore del canale col solo codice.
    val st503 = MealDelegateLogic.parseStatus(503, null)
    check(st503.state == MealDelegateState.ERRORE_CANALE) { "503 senza corpo = ERRORE_CANALE" }
    check(MealDelegateLogic.statusText(st503).contains("503")) { "codice 503 nel testo" }

    // Invarianti di classificazione preesistenti.
    check(MealDelegateLogic.parseResponse(200, """{"ok":true,"delega":"attiva"}""") == MealDelegateState.ATTIVA) { "attiva invariata" }
    check(MealDelegateLogic.parseResponse(401, """{"ok":false}""") == MealDelegateState.JWT_NON_VALIDO) { "401 invariato" }
    check(MealDelegateLogic.parseResponse(400, """{"ok":false}""") == MealDelegateState.DATI_MANCANTI) { "400 invariato" }
    check(MealDelegateLogic.parseResponse(200, """{"ok":true,"delega":"in_attesa"}""") == MealDelegateState.UNKNOWN) { "2xx fuori insieme resta UNKNOWN" }
    check(MealDelegateLogic.parseResponse(null, """{"ok":true,"delega":"attiva"}""") == MealDelegateState.UNKNOWN) { "status nullo (nessuna risposta) resta UNKNOWN" }
    check(MealDelegateLogic.statusText(MealDelegateState.UNKNOWN).contains("non riconosciuta")) { "UNKNOWN conserva il suo testo" }

    println("MealDelegateErroreCanale1005 OK: errore del canale distinto, causa e codice dichiarati, invarianti intatti")
}
