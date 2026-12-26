import it.evoluzione.evo4.ui.sessioni.SessionServiceLogic

/**
 * Check host lotto 616 (fronte E5): watchdog del monitoraggio —
 * attivo ma fermo oltre soglia (240 s senza tick/avvio) = piantato,
 * il servizio ricrea il controller da solo; attivo e fresco, fermo
 * per scelta, o attivita' ignota = nessun intervento.
 */
fun main() {
    val now = 100_000L
    check(SessionServiceLogic.shouldWatchdogRestart(true, now - 241, now)) { "attivo e fermo da 241 s: watchdog" }
    check(!SessionServiceLogic.shouldWatchdogRestart(true, now - 240, now)) { "alla soglia esatta: non ancora" }
    check(!SessionServiceLogic.shouldWatchdogRestart(true, now - 10, now)) { "attivo e fresco: nessun intervento" }
    check(!SessionServiceLogic.shouldWatchdogRestart(false, now - 10_000, now)) { "fermo per scelta: mai riavviato" }
    check(!SessionServiceLogic.shouldWatchdogRestart(true, null, now)) { "attivita' ignota: nessun intervento alla cieca" }
    println("Watchdog616Check OK")
}
