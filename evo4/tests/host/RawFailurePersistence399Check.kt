import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawFailureHistory
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawFailureHistoryLogic

/** Passo 399 (A, fronte 1): persistenza storico fallimenti grezzi — round-trip, parse tollerante, provenienza dichiarata. */
fun main() {
    val h = GoogleHealthRawFailureHistory(5, 3, "timeout di rete")
    val raw = GoogleHealthRawFailureHistoryLogic.serializeFailureHistory(h)
    check(raw == "5|3|timeout di rete") { "serializzazione deterministica: $raw" }
    // Passo 402: il parse dichiara la provenienza (restored=true); i conteggi restano esatti.
    check(GoogleHealthRawFailureHistoryLogic.parseFailureHistory(raw) == h.copy(restored = true)) { "round-trip esatto con provenienza" }
    // Motivo con separatori/a-capo: ripulito in serializzazione, mai spezzato in campi extra.
    val dirty = GoogleHealthRawFailureHistory(2, 1, "errore | rete\ncaduta")
    val parsedDirty = GoogleHealthRawFailureHistoryLogic.parseFailureHistory(
        GoogleHealthRawFailureHistoryLogic.serializeFailureHistory(dirty))
    check(parsedDirty.failuresTotal == 2 && parsedDirty.consecutiveFailures == 1 &&
        parsedDirty.lastFailureDetail == "errore   rete caduta") { "motivo ripulito: $parsedDirty" }
    // Parse tollerante: nulla di inventato.
    check(GoogleHealthRawFailureHistoryLogic.parseFailureHistory(null).failuresTotal == 0) { "null = vuoto" }
    check(GoogleHealthRawFailureHistoryLogic.parseFailureHistory("").failuresTotal == 0) { "vuoto = vuoto" }
    check(GoogleHealthRawFailureHistoryLogic.parseFailureHistory("abc|1|x").failuresTotal == 0) { "non numerico = vuoto" }
    check(GoogleHealthRawFailureHistoryLogic.parseFailureHistory("2|5|x").failuresTotal == 0) { "consecutivi > totale = vuoto" }
    check(GoogleHealthRawFailureHistoryLogic.parseFailureHistory("-1|0|x").failuresTotal == 0) { "negativo = vuoto" }
    check(GoogleHealthRawFailureHistoryLogic.parseFailureHistory("0|0|").failuresTotal == 0) { "zero = vuoto" }
    check(GoogleHealthRawFailureHistoryLogic.parseFailureHistory("3|0|")
        .lastFailureDetail == "motivo non dichiarato dal giro") { "motivo vuoto = dichiarato, mai inventato" }
    // Provenienza: solo con fallimenti reali E storico ripristinato (passo 403: h e' di sessione, restored=false).
    check(GoogleHealthRawFailureHistoryLogic.restoredText(GoogleHealthRawFailureHistory.EMPTY) == null) { "vuoto = nessuna provenienza" }
    check(GoogleHealthRawFailureHistoryLogic.restoredText(h) == null) { "sessione (403): nessuna provenienza da ripristino" }
    val rt = GoogleHealthRawFailureHistoryLogic.restoredText(GoogleHealthRawFailureHistoryLogic.parseFailureHistory(raw))
    check(rt != null && rt.contains("ripristinato da sessioni precedenti") && rt.contains("mai azzerati")) {
        "provenienza dichiarata: $rt" }
    // Un giro OK dopo il ripristino azzera i consecutivi anche nel testo persistito.
    val afterOk = GoogleHealthRawFailureHistoryLogic.recordSuccess(
        GoogleHealthRawFailureHistoryLogic.parseFailureHistory(raw))
    check(GoogleHealthRawFailureHistoryLogic.parseFailureHistory(
        GoogleHealthRawFailureHistoryLogic.serializeFailureHistory(afterOk)).consecutiveFailures == 0) {
        "OK persistito: consecutivi azzerati, totale conservato" }
    println("RawFailurePersistence399Check OK")
}
