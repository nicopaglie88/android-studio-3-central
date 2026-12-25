import it.evoluzione.evo4.data.remote.RefreshRequestStatus
import it.evoluzione.evo4.ui.evoluzione.RefreshWaitLogic
import java.io.File

/**
 * Lotto 598 (Aggiornamento all'apertura e a tasto, richiesta Nicola
 * 2026-12-25 19:10): macchina a stati dell'attesa attiva (polling
 * ~25 s, tetto 15 min, DONE = ricarica sul posto, FAILED/timeout =
 * dichiarazioni oneste) e soglia dichiarata per la richiesta
 * automatica all'apertura (istante grezzi > 2 ore o nessun dato di
 * oggi). Wiring nel ViewModel verificato per lettura sorgenti.
 */
fun main() {
    check(RefreshWaitLogic.POLL_INTERVAL_MS in 20_000L..30_000L) { "intervallo polling fuori 20-30 s: ${RefreshWaitLogic.POLL_INTERVAL_MS}" }
    check(RefreshWaitLogic.MAX_WAIT_MS == 25 * 60_000L) // lotto 601: tetto alzato da 15 a 25 min (giro in coda ~19+ min sul campo) { "tetto attesa: ${RefreshWaitLogic.MAX_WAIT_MS}" }
    check(RefreshWaitLogic.OPEN_STALE_THRESHOLD_MS == 2 * 3_600_000L) { "soglia apertura: ${RefreshWaitLogic.OPEN_STALE_THRESHOLD_MS}" }

    check(RefreshWaitLogic.nextAction(RefreshRequestStatus.DONE, 1_000L) == RefreshWaitLogic.WaitAction.RELOAD_IN_PLACE) { "DONE deve ricaricare sul posto" }
    check(RefreshWaitLogic.nextAction(RefreshRequestStatus.DONE, RefreshWaitLogic.MAX_WAIT_MS + 1) == RefreshWaitLogic.WaitAction.RELOAD_IN_PLACE) { "DONE vince anche al tetto" }
    check(RefreshWaitLogic.nextAction(RefreshRequestStatus.FAILED, 1_000L) == RefreshWaitLogic.WaitAction.STOP_FAILED) { "FAILED deve fermare con dichiarazione" }
    check(RefreshWaitLogic.nextAction(RefreshRequestStatus.PENDING, 60_000L) == RefreshWaitLogic.WaitAction.KEEP_WAITING) { "PENDING entro tetto continua" }
    check(RefreshWaitLogic.nextAction(null, 60_000L) == RefreshWaitLogic.WaitAction.KEEP_WAITING) { "lettura non riuscita (null) continua, mai presunta" }
    check(RefreshWaitLogic.nextAction(RefreshRequestStatus.PENDING, RefreshWaitLogic.MAX_WAIT_MS) == RefreshWaitLogic.WaitAction.STOP_TIMEOUT) { "al tetto: stop onesto" }
    check(RefreshWaitLogic.TIMEOUT_TEXT.contains("ancora in arrivo") && !RefreshWaitLogic.TIMEOUT_TEXT.contains("Aggiornato:")) { "testo tetto onesto: ${RefreshWaitLogic.TIMEOUT_TEXT}" }
    check(RefreshWaitLogic.waitingText(0L).contains("in corso")) { "testo attesa iniziale" }

    // Soglia apertura: fresco (30 min) = niente richiesta; fermo (3 h) = richiesta; ignoto = niente spari alla cieca
    check(!RefreshWaitLogic.shouldRequestOnOpen("2026-12-25T18:30:00Z", "2026-12-25T19:00:00Z")) { "dato fresco: nessuna richiesta all'apertura" }
    check(RefreshWaitLogic.shouldRequestOnOpen("2026-12-25T16:00:00Z", "2026-12-25T19:00:00Z")) { "dato fermo da 3 h: richiesta all'apertura" }
    check(!RefreshWaitLogic.shouldRequestOnOpen(null, "2026-12-25T19:00:00Z")) { "istante ignoto: nessuna richiesta automatica" }
    check(!RefreshWaitLogic.shouldRequestOnOpen("non-una-data", "2026-12-25T19:00:00Z")) { "istante illeggibile: nessuna richiesta" }
    check(RefreshWaitLogic.dataCoversToday("2026-12-25", "2026-12-25")) { "oggi coperto" }
    check(!RefreshWaitLogic.dataCoversToday("2026-12-24", "2026-12-25")) { "ieri non copre oggi" }
    check(!RefreshWaitLogic.dataCoversToday(null, "2026-12-25")) { "nessun dato: non coperto" }

    // Wiring (lettura sorgenti): attesa attiva dopo Aggiorna, refreshOnOpen chiamato da MainActivity
    val vm = File("app/src/main/java/it/evoluzione/evo4/ui/evoluzione/EvoluzioneViewModel.kt").readText()
    check(vm.contains("awaitRefreshCompletion(today, reqId)")) { "attesa attiva non agganciata a manualRefresh" }
    check(vm.contains("fun refreshOnOpen(") && vm.contains("RefreshWaitLogic.shouldRequestOnOpen")) { "refreshOnOpen assente o senza soglia" }
    val main = File("app/src/main/java/it/evoluzione/evo4/MainActivity.kt").readText()
    check(main.contains("evoluzioneViewModel.refreshOnOpen()")) { "MainActivity non chiama refreshOnOpen all'avvio" }

    println("RefreshWait598Check OK: polling 25 s, tetto 25 min (lotto 601), DONE ricarica sul posto, soglia apertura 2 h / copertura oggi")
}
