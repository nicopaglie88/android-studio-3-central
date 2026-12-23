import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawFailureHistory
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawFailureHistoryLogic

/**
 * Verifica host passo 398 (A, fronte 1): diagnosi di ricorrenza dei
 * fallimenti grezzi — nessun fallimento = null; 1-2 consecutivi =
 * episodio in corso; 3+ consecutivi = BLOCCO RICORRENTE dichiarato
 * col motivo dell'ultimo giro cosi' com'e'; giro OK dopo fallimenti
 * = fallimenti alle spalle, nessun blocco in corso.
 */
fun main() {
    check(GoogleHealthRawFailureHistoryLogic.recurrenceText(GoogleHealthRawFailureHistory.EMPTY) == null) {
        "nessun fallimento: nessuna diagnosi" }

    var h = GoogleHealthRawFailureHistoryLogic.recordFailure(GoogleHealthRawFailureHistory.EMPTY, "timeout")
    val ep = GoogleHealthRawFailureHistoryLogic.recurrenceText(h)!!
    check(ep.contains("episodio in corso") && ep.contains("1 giri falliti di fila")) { "episodio: $ep" }

    h = GoogleHealthRawFailureHistoryLogic.recordFailure(h, "timeout")
    h = GoogleHealthRawFailureHistoryLogic.recordFailure(h, "HTTP 544 dichiarato")
    val rec = GoogleHealthRawFailureHistoryLogic.recurrenceText(h)!!
    check(rec.contains("BLOCCO RICORRENTE") && rec.contains("3 giri falliti di fila") &&
        rec.contains("HTTP 544 dichiarato") && rec.contains("non presunta")) { "ricorrente col motivo dichiarato: $rec" }

    h = GoogleHealthRawFailureHistoryLogic.recordSuccess(h)
    val past = GoogleHealthRawFailureHistoryLogic.recurrenceText(h)!!
    check(past.contains("alle spalle") && past.contains("3 fallimenti") && past.contains("nessun blocco in corso")) {
        "dopo giro OK: $past" }

    println("RawFailureRecurrence398Check OK")
}
