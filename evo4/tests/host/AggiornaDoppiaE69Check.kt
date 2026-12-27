import it.evoluzione.evo4.ui.evoluzione.ManualRefreshLogic

/**
 * Lotto 805 (E69): una seconda richiesta «Aggiorna» non parte mentre
 * una precedente e' ancora attiva in QUALSIASI fase: rilettura locale
 * (manualRunning), import Health Connect (hcRunning) o attesa del giro
 * server (waitRunning). Caso reale chat 6: n.52 partita con n.51
 * PENDING perche' la guardia ignorava l'attesa server.
 */
fun main() {
    check(ManualRefreshLogic.canStart(false, false, false)) { "tutto fermo: deve partire" }
    check(!ManualRefreshLogic.canStart(true, false, false)) { "locale in corso: bloccata" }
    check(!ManualRefreshLogic.canStart(false, true, false)) { "HC in corso: bloccata" }
    check(!ManualRefreshLogic.canStart(false, false, true)) { "attesa server in corso: bloccata (caso 51/52)" }
    check(!ManualRefreshLogic.canStart(true, true, true)) { "tutto attivo: bloccata" }
    println("AggiornaDoppiaE69Check OK: canStart blocca anche l'attesa server")
}
