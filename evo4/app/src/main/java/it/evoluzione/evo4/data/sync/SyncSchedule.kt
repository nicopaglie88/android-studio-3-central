package it.evoluzione.evo4.data.sync

/**
 * Politica della sync periodica in background (logica pura, verificata su host).
 *
 * - Lavoro unico WorkManager [WORK_NAME]: riprogrammarlo non crea duplicati
 *   (in MainActivity si usa ExistingPeriodicWorkPolicy.KEEP).
 * - Intervallo [INTERVAL_HOURS] ore con flex [FLEX_HOURS] ore, vincolo di
 *   rete connessa, backoff esponenziale da [BACKOFF_MINUTES] minuti: sono i
 *   valori che EvoSyncWorker passa a WorkManager, nessun altro intervallo
 *   viene dichiarato in UI o nei testi.
 * - Finestra [WINDOW_DAYS] giorni, la stessa della sync manuale: la sync
 *   periodica non copre piu' giorni di quella dichiarata sul pulsante.
 * - Esiti onesti: senza sorgente collegata il giro e' SALTATO (successo
 *   WorkManager, nessun retry, nessun dato scaricato, watermark fermo);
 *   con sorgente collegata un errore di rete/transitorio e' RETRY
 *   (WorkManager riprova con backoff); un giro completato e' SUCCESS
 *   anche se tutto era gia' presente (replay senza duplicati).
 */
object SyncSchedule {
    const val WORK_NAME: String = "evo4_periodic_sync"
    const val INTERVAL_HOURS: Long = 6L
    const val FLEX_HOURS: Long = 1L
    const val WINDOW_DAYS: Int = 7
    const val BACKOFF_MINUTES: Long = 30L
    const val REQUIRES_NETWORK: Boolean = true

    /** WorkManager rifiuta intervalli periodici sotto i 15 minuti e flex > intervallo. */
    fun isValid(): Boolean =
        INTERVAL_HOURS >= 1 && FLEX_HOURS in 1..INTERVAL_HOURS &&
            WINDOW_DAYS in 1..SyncCoordinator.MAX_DAYS && BACKOFF_MINUTES >= 10

    fun scheduleText(): String =
        "Sync periodica ogni $INTERVAL_HOURS ore (finestra $WINDOW_DAYS giorni, solo con rete): " +
            "senza sorgente collegata il giro viene saltato e non scarica nulla"

    fun outcomeFor(remoteConnected: Boolean, failed: Boolean): PeriodicOutcome = when {
        !remoteConnected -> PeriodicOutcome.SKIPPED_NOT_CONNECTED
        failed -> PeriodicOutcome.RETRY
        else -> PeriodicOutcome.SUCCESS
    }
}

enum class PeriodicOutcome { SKIPPED_NOT_CONNECTED, RETRY, SUCCESS }
