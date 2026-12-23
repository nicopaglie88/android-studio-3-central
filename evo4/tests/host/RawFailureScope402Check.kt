import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawFailureHistory
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawFailureHistoryLogic

/**
 * Verifica host passo 402 (A, fronte 1): ambito dichiarato dei testi
 * dello storico fallimenti grezzi — uno storico nato in sessione dice
 * «in questa sessione»; uno RIPRISTINATO dalla persistenza (passo 399)
 * dichiara «storico persistito (sessione corrente e sessioni
 * precedenti)» in conteggio e diagnosi, mai «in questa sessione» da
 * solo; la provenienza sopravvive a nuovi giri registrati dopo il
 * ripristino e al round-trip di persistenza.
 */
fun main() {
    // Storico di sessione: ambito invariato (passi 397/398).
    var fresh = GoogleHealthRawFailureHistoryLogic.recordFailure(GoogleHealthRawFailureHistory.EMPTY, "timeout")
    check(!fresh.restored) { "storico nuovo: non ripristinato" }
    check(GoogleHealthRawFailureHistoryLogic.failureText(fresh)!!.contains("falliti in questa sessione: 1")) {
        "sessione: ambito sessione nel conteggio" }
    check(GoogleHealthRawFailureHistoryLogic.recurrenceText(fresh)!!.contains("di fila in questa sessione")) {
        "sessione: ambito sessione nella diagnosi" }

    // Storico ripristinato: ambito persistito in conteggio e diagnosi.
    val restored = GoogleHealthRawFailureHistoryLogic.parseFailureHistory("4|3|HTTP 544 dichiarato")
    check(restored.restored) { "parse: provenienza ripristinata nello storico" }
    val ft = GoogleHealthRawFailureHistoryLogic.failureText(restored)!!
    check(ft.contains("falliti nello storico persistito (sessione corrente e sessioni precedenti): 4") &&
        !ft.contains("in questa sessione:")) { "ripristinato: ambito onesto nel conteggio: $ft" }
    val rt = GoogleHealthRawFailureHistoryLogic.recurrenceText(restored)!!
    check(rt.contains("BLOCCO RICORRENTE") && rt.contains("di fila nello storico persistito") &&
        rt.contains("HTTP 544 dichiarato")) { "ripristinato: ambito onesto nella diagnosi ricorrente: $rt" }

    // La provenienza sopravvive ai giri registrati dopo il ripristino.
    val afterFail = GoogleHealthRawFailureHistoryLogic.recordFailure(restored, "timeout")
    check(afterFail.restored && afterFail.failuresTotal == 5) { "nuovo fallimento: provenienza conservata" }
    val afterOk = GoogleHealthRawFailureHistoryLogic.recordSuccess(restored)
    check(afterOk.restored && afterOk.consecutiveFailures == 0) { "giro OK: provenienza conservata" }
    check(GoogleHealthRawFailureHistoryLogic.recurrenceText(afterOk)!!.contains("alle spalle nello storico persistito")) {
        "ripristinato dopo OK: ambito onesto" }

    // Round-trip: serializza invariato, il parse ri-dichiara il ripristino.
    val raw = GoogleHealthRawFailureHistoryLogic.serializeFailureHistory(restored)
    check(raw == "4|3|HTTP 544 dichiarato") { "serializzazione invariata: $raw" }
    check(GoogleHealthRawFailureHistoryLogic.parseFailureHistory(raw).restored) { "round-trip: ripristino ri-dichiarato" }

    println("RawFailureScope402Check OK")
}
