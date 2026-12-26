import it.evoluzione.evo4.data.remote.RefreshRequestRecord
import it.evoluzione.evo4.data.remote.RefreshRequestStatus
import it.evoluzione.evo4.ui.evoluzione.RefreshWaitLogic
import java.io.File

/**
 * Lotto 628 (audit ottimizzazioni 2026-12-26, voce 4): lo stato
 * «Aggiorna» deve CHIUDERE onestamente quando il giro server e'
 * chiuso, senza restare «in corso» fino al tetto da 25 minuti.
 * Tre falle provate dal codice sulla build 897:
 * (1) STOP_TIMEOUT non azzerava manualRefreshRequestId: una
 *     refresh() successiva rileggeva la richiesta PENDING e la riga
 *     tornava a «Aggiornamento in corso…» dopo il timeout;
 * (2) letture di stato null (rete/RLS/sessione scaduta) tenevano
 *     l'attesa «in corso» per l'intero tetto anche a giro server
 *     gia' chiuso;
 * (3) stato UNKNOWN con handled_at valorizzato (giro evaso lato
 *     server) veniva atteso fino al tetto.
 */
fun main() {
    fun rec(status: RefreshRequestStatus, handledAt: String?) =
        RefreshRequestRecord(id = 26, family = "both", status = status, requestedAt = "2026-12-26T12:22:00Z", handledAt = handledAt)

    // Stati terminali noti: invariati
    check(RefreshWaitLogic.nextActionForRecord(rec(RefreshRequestStatus.DONE, "2026-12-26T12:30:00Z"), 60_000L, 0) == RefreshWaitLogic.WaitAction.RELOAD_IN_PLACE) { "DONE ricarica sul posto" }
    check(RefreshWaitLogic.nextActionForRecord(rec(RefreshRequestStatus.FAILED, "2026-12-26T12:30:00Z"), 60_000L, 0) == RefreshWaitLogic.WaitAction.STOP_FAILED) { "FAILED chiude con dichiarazione" }
    check(RefreshWaitLogic.nextActionForRecord(rec(RefreshRequestStatus.PENDING, null), 60_000L, 0) == RefreshWaitLogic.WaitAction.KEEP_WAITING) { "PENDING entro tetto continua" }

    // (3) UNKNOWN evaso = giro chiuso lato server: stop dichiarato, mai attesa al tetto
    check(RefreshWaitLogic.nextActionForRecord(rec(RefreshRequestStatus.UNKNOWN, "2026-12-26T12:30:00Z"), 60_000L, 0) == RefreshWaitLogic.WaitAction.STOP_UNKNOWN_CLOSED) { "UNKNOWN con handled_at deve chiudere" }
    check(RefreshWaitLogic.nextActionForRecord(rec(RefreshRequestStatus.UNKNOWN, null), 60_000L, 0) == RefreshWaitLogic.WaitAction.KEEP_WAITING) { "UNKNOWN senza handled_at continua (giro non evaso)" }
    check(RefreshWaitLogic.nextActionForRecord(rec(RefreshRequestStatus.UNKNOWN, "  "), 60_000L, 0) == RefreshWaitLogic.WaitAction.KEEP_WAITING) { "handled_at vuoto non chiude" }

    // (2) Letture null consecutive: sotto soglia si continua, alla soglia si chiude onestamente
    val maxNull = RefreshWaitLogic.MAX_CONSECUTIVE_UNREADABLE_READS
    check(maxNull in 3..12) { "soglia letture illeggibili ragionevole: $maxNull" }
    check(RefreshWaitLogic.nextActionForRecord(null, 60_000L, maxNull - 1) == RefreshWaitLogic.WaitAction.KEEP_WAITING) { "null sotto soglia continua" }
    check(RefreshWaitLogic.nextActionForRecord(null, 60_000L, maxNull) == RefreshWaitLogic.WaitAction.STOP_UNREADABLE) { "null alla soglia chiude onestamente" }
    check(RefreshWaitLogic.UNREADABLE_TEXT.contains("non verificabile") && !RefreshWaitLogic.UNREADABLE_TEXT.contains("Aggiornato:")) { "testo illeggibile onesto: ${RefreshWaitLogic.UNREADABLE_TEXT}" }
    // Un record leggibile azzera il contatore nella logica del ViewModel: DONE vince anche con contatore alto
    check(RefreshWaitLogic.nextActionForRecord(rec(RefreshRequestStatus.DONE, "2026-12-26T12:30:00Z"), 60_000L, maxNull + 5) == RefreshWaitLogic.WaitAction.RELOAD_IN_PLACE) { "DONE vince sul contatore illeggibili" }
    check(RefreshWaitLogic.nextActionForRecord(rec(RefreshRequestStatus.FAILED, "2026-12-26T12:30:00Z"), 60_000L, maxNull + 5) == RefreshWaitLogic.WaitAction.STOP_FAILED) { "FAILED vince sul contatore illeggibili" }

    // Tetto: PENDING al tetto resta STOP_TIMEOUT (firma storica a 2 argomenti invariata)
    check(RefreshWaitLogic.nextAction(RefreshRequestStatus.PENDING, RefreshWaitLogic.MAX_WAIT_MS) == RefreshWaitLogic.WaitAction.STOP_TIMEOUT) { "tetto invariato" }
    check(RefreshWaitLogic.nextAction(null as RefreshRequestStatus?, 60_000L) == RefreshWaitLogic.WaitAction.KEEP_WAITING) { "singolo null storico continua" }

    // (1) Cablaggio nel ViewModel: ogni ramo terminale chiude; il timeout azzera l'id
    val vm = File("app/src/main/java/it/evoluzione/evo4/ui/evoluzione/EvoluzioneViewModel.kt").readText()
    check(vm.contains("STOP_UNKNOWN_CLOSED") && vm.contains("STOP_UNREADABLE")) { "nuovi rami di chiusura non cablati nel ViewModel" }
    check(vm.contains("consecutiveUnreadable")) { "contatore letture illeggibili non cablato" }
    val timeoutBlock = vm.substringAfter("WaitAction.STOP_TIMEOUT -> {").substringBefore("WaitAction.KEEP_WAITING")
    check(timeoutBlock.contains("manualRefreshRequestId = null")) { "STOP_TIMEOUT deve azzerare manualRefreshRequestId (falla 1)" }
    val unreadableBlock = vm.substringAfter("WaitAction.STOP_UNREADABLE -> {").substringBefore("WaitAction.STOP_TIMEOUT")
    check(unreadableBlock.contains("RefreshWaitLogic.UNREADABLE_TEXT")) { "STOP_UNREADABLE deve dichiarare il testo onesto" }
    check(!unreadableBlock.contains("manualRefreshRequestId = null")) { "STOP_UNREADABLE conserva l'id per la chiusura tardiva da refresh()" }

    println("RefreshClose628Check OK: UNKNOWN evaso chiude, letture null consecutive chiudono onestamente, timeout azzera l'id")
}
