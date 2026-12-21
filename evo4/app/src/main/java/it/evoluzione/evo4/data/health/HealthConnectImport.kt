package it.evoluzione.evo4.data.health

import it.evoluzione.evo4.data.sync.ApplyResult
import it.evoluzione.evo4.evoluzione.DataSource
import it.evoluzione.evo4.evoluzione.SourceStatus

/**
 * Cablaggio Health Connect -> app (passo 28, logica pura): stato fonte,
 * testo onesto e riepilogo import. Il lettore Android (passo 27) legge,
 * [HealthConnectMapping] traduce, EvoRepository.applyHealthConnect persiste
 * con la stessa idempotenza del SyncEngine; qui vive SOLO la decisione di
 * stato/testo, verificabile su host senza dispositivo.
 *
 * Onestà:
 * - fonte «Collegata» SOLO se HC è AVAILABLE e non manca nessun permesso
 *   di sola lettura: disponibilità o permessi parziali NON sono un
 *   collegamento (niente dati letti a metà spacciati per completi);
 * - Zepp (bilancia) passa dallo stesso canale HC: collegata solo nelle
 *   stesse condizioni, e il riepilogo lo dichiara; dal passo 235 il record
 *   peso porta source «zepp» SOLO se l'origine reale nei metadati HC e'
 *   un'app Zepp (HealthConnectOrigin), mai attribuita a sensazione;
 * - import senza record = «nessun dato», mai «aggiornato» generico;
 *   valori scartati dal mapping restano conteggiati e dichiarati.
 */
object HealthConnectImport {
    const val IMPORT_LABEL: String = "Importa da Health Connect (ultimi 7 giorni)"
    const val IMPORT_RUNNING_LABEL: String = "Lettura Health Connect in corso…"
    const val IMPORT_DAYS: Int = HealthConnectPlan.DEFAULT_READ_DAYS

    /** Collegata solo con disponibilità piena e zero permessi mancanti. */
    fun isConnected(availability: HcAvailability, missing: Set<String>): Boolean =
        availability == HcAvailability.AVAILABLE && missing.isEmpty()

    fun statuses(availability: HcAvailability, missing: Set<String>): List<SourceStatus> {
        val connected = isConnected(availability, missing)
        return listOf(
            SourceStatus(DataSource.HEALTH_CONNECT, connected),
            // La bilancia Zepp arriva via Health Connect: stesso canale, stessa condizione.
            SourceStatus(DataSource.ZEPP_BILANCIA, connected),
        )
    }

    /** Testo di stato della fonte HC: distingue non disponibile / da aggiornare / permessi mancanti / collegata. */
    fun statusText(availability: HcAvailability, missing: Set<String>): String = when {
        availability == HcAvailability.UNAVAILABLE ->
            "Health Connect non disponibile su questo dispositivo"
        availability == HcAvailability.UPDATE_REQUIRED ->
            "Health Connect richiede un aggiornamento del provider"
        missing.isNotEmpty() ->
            "Permessi Health Connect mancanti (${missing.size} di ${HealthConnectPlan.READ_PERMISSIONS.size}): import non eseguito"
        else -> "Collegata"
    }

    /**
     * Riepilogo import onesto. [applied] null = import non eseguito
     * (disponibilità/permessi): il testo lo dichiara e non conta valori.
     */
    fun summarize(
        availability: HcAvailability,
        missing: Set<String>,
        mapping: HcMappingResult,
        applied: ApplyResult?,
    ): String {
        if (applied == null) return statusText(availability, missing)
        val rejectedNote = if (mapping.rejected.isEmpty()) ""
            else " · ${mapping.rejected.size} valori scartati fuori range (dichiarati nel mapping)"
        val zeppNote = if (mapping.records.any { it.source == HealthConnectOrigin.SOURCE_ZEPP }) " · peso attribuito a Zepp (origine verificata nei metadati Health Connect)" else ""
        return when {
            mapping.records.isEmpty() && mapping.rejected.isEmpty() ->
                "Health Connect: nessun dato negli ultimi $IMPORT_DAYS giorni, nessun valore scritto"
            applied.inserted == 0 && applied.updated == 0 ->
                "Health Connect: già aggiornato, ${applied.skipped} valori invariati, nessun duplicato$rejectedNote$zeppNote"
            else ->
                "Health Connect: ${applied.inserted} valori nuovi, ${applied.updated} aggiornati, ${applied.skipped} invariati$rejectedNote$zeppNote"
        }
    }
}
