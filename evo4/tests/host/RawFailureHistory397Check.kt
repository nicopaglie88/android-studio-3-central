import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawFailureHistory
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawFailureHistoryLogic

/**
 * Verifica host passo 397 (fronte 1): storico dei giri grezzi FALLITI
 * di sessione — conteggi totali/consecutivi, ultimo motivo dichiarato
 * cosi' com'e', motivo vuoto dichiarato mai inventato, giro OK che
 * azzera solo i consecutivi, fallimenti mai presentati come giri.
 */
fun main() {
    check(GoogleHealthRawFailureHistoryLogic.failureText(GoogleHealthRawFailureHistory.EMPTY) == null) {
        "nessun fallimento: nessun testo" }

    var h = GoogleHealthRawFailureHistoryLogic.recordFailure(GoogleHealthRawFailureHistory.EMPTY, "timeout di rete dichiarato")
    h = GoogleHealthRawFailureHistoryLogic.recordFailure(h, "  ")
    check(h.failuresTotal == 2 && h.consecutiveFailures == 2) { "due fallimenti contati: $h" }
    check(h.lastFailureDetail == "motivo non dichiarato dal giro") {
        "motivo vuoto dichiarato, mai inventato: ${h.lastFailureDetail}" }

    h = GoogleHealthRawFailureHistoryLogic.recordSuccess(h)
    check(h.failuresTotal == 2 && h.consecutiveFailures == 0 && h.lastFailureDetail != null) {
        "giro OK: azzera solo i consecutivi, totale e motivo restano: $h" }

    h = GoogleHealthRawFailureHistoryLogic.recordFailure(h, "HTTP 403 RLS")
    val text = GoogleHealthRawFailureHistoryLogic.failureText(h)!!
    check(text.contains("falliti in questa sessione: 3") && text.contains("consecutivi: 1") &&
        text.contains("HTTP 403 RLS") && text.contains("non sono giri completati")) {
        "testo onesto con conteggi, motivo e distinzione dai giri: $text" }

    println("RawFailureHistory397Check OK")
}
