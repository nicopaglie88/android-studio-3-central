import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawFailureHistory
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawFailureHistoryLogic

/**
 * Verifica host passo 403 (A, fronte 1): la provenienza da ripristino
 * (restoredText) si dichiara SOLO per uno storico davvero ripristinato
 * dalla persistenza. Finora la guardia era solo nel ViewModel (flag
 * separato): la logica pura affermava «ripristinato da sessioni
 * precedenti» per qualsiasi storico non vuoto, anche nato in questa
 * sessione. Ora la guardia sta nella logica stessa.
 */
fun main() {
    // Storico nato in sessione, con fallimenti: NESSUNA provenienza.
    var fresh = GoogleHealthRawFailureHistoryLogic.recordFailure(GoogleHealthRawFailureHistory.EMPTY, "timeout")
    fresh = GoogleHealthRawFailureHistoryLogic.recordFailure(fresh, "HTTP 544")
    check(fresh.failuresTotal == 2 && !fresh.restored) { "sessione: storico non ripristinato" }
    check(GoogleHealthRawFailureHistoryLogic.restoredText(fresh) == null) {
        "sessione: nessuna provenienza da ripristino dichiarata" }
    // Anche dopo un giro OK resta di sessione: nessuna provenienza.
    check(GoogleHealthRawFailureHistoryLogic.restoredText(
        GoogleHealthRawFailureHistoryLogic.recordSuccess(fresh)) == null) { "sessione dopo OK: nessuna provenienza" }

    // Storico ripristinato dal parse: provenienza dichiarata.
    val restored = GoogleHealthRawFailureHistoryLogic.parseFailureHistory("2|1|timeout")
    val rt = GoogleHealthRawFailureHistoryLogic.restoredText(restored)
    check(rt != null && rt.contains("ripristinato da sessioni precedenti")) { "ripristinato: provenienza dichiarata: $rt" }
    // Ripristinato ma vuoto: nessuna provenienza (parse di zero = EMPTY, restored=false).
    check(GoogleHealthRawFailureHistoryLogic.restoredText(
        GoogleHealthRawFailureHistoryLogic.parseFailureHistory("0|0|")) == null) { "vuoto: nessuna provenienza" }
    check(GoogleHealthRawFailureHistoryLogic.restoredText(GoogleHealthRawFailureHistory.EMPTY) == null) {
        "EMPTY: nessuna provenienza" }

    println("RawFailureProvenance403Check OK")
}
