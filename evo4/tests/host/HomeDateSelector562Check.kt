import it.evoluzione.evo4.ui.home.*

/**
 * Lotto 562 (nota dal campo 2026-12-25 13:35): accanto alla data
 * di un giorno passato NON deve comparire la scritta «Oggi»
 * leggibile come etichetta di quel giorno. L'azione di ritorno
 * e' «Torna a oggi» (forma da pulsante in schermata), compare
 * solo guardando un altro giorno; freccia avanti e selettore
 * restano fermi a oggi.
 */
fun main() {
    check(BACK_TO_TODAY_LABEL == "Torna a oggi") { "etichetta azione: $BACK_TO_TODAY_LABEL" }
    check(BACK_TO_TODAY_LABEL != "Oggi") { "mai la sola scritta Oggi" }
    // Caso dal campo: vista del 24/12, oggi reale 25/12.
    check(showBackToToday("2026-12-24", "2026-12-25")) { "su un giorno passato il ritorno a oggi compare" }
    check(!showBackToToday("2026-12-25", "2026-12-25")) { "guardando oggi nessun ritorno" }
    check(!showBackToToday("non-data", "2026-12-25")) { "data non valida: nessun ritorno presunto" }
    check(!showBackToToday("2026-12-24", "non-data")) { "oggi non valido: nessun ritorno presunto" }
    // Freccia avanti: attiva solo prima di oggi.
    check(canGoForward("2026-12-24", "2026-12-25")) { "ieri: avanti attivo" }
    check(!canGoForward("2026-12-25", "2026-12-25")) { "oggi: avanti fermo" }
    check(!canGoForward("2026-12-26", "2026-12-25")) { "futuro: avanti fermo" }
    // Selettore: mai oltre oggi.
    check(clampPickedToToday("2026-12-20", "2026-12-25") == "2026-12-20") { "giorno passato scelto: resta" }
    check(clampPickedToToday("2026-12-25", "2026-12-25") == "2026-12-25") { "oggi scelto: resta" }
    check(clampPickedToToday("2026-12-31", "2026-12-25") == "2026-12-25") { "futuro scelto: fermo a oggi" }
    check(clampPickedToToday("non-data", "2026-12-25") == "2026-12-25") { "scelta non valida: fermo a oggi, mai presunta" }
    // Famiglia 518: al cambio di giorno di calendario la Home si
    // ricarica su oggi (todayIso ricalcolato a ogni caricamento).
    check(HomeDateLogic.shouldResetToToday("2026-12-24", "2026-12-25", "2026-12-24")) {
        "giorno di calendario cambiato: reset a oggi" }
    println("HomeDateSelector562Check OK: ritorno «Torna a oggi» solo su altri giorni, avanti/selettore fermi a oggi")
}
