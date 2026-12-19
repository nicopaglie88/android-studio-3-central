package it.evoluzione.evo4.data.fitbit

import it.evoluzione.evo4.data.sync.ApplyResult
import it.evoluzione.evo4.data.sync.SyncCoordinator
import it.evoluzione.evo4.evoluzione.DataSource
import it.evoluzione.evo4.evoluzione.SourceStatus

/**
 * Orchestrazione import Fitbit lato dati (passo 32, logica pura): stato
 * fonte, finestra, testo onesto e riepilogo. Il fetcher server futuro
 * (Supabase Edge Function) scarichera' i payload, [FitbitPayloadParsing]
 * li assemblera', [FitbitMapping] li tradurra' e
 * EvoRepository.applyFitbit li persistera' con la stessa idempotenza del
 * SyncEngine; qui vive SOLO la decisione di stato/testo, verificabile su
 * host senza rete, token o dispositivo.
 *
 * Onesta':
 * - fonte «Collegata» SOLO se il fetcher server e' configurato E il
 *   consenso OAuth di Nicola e' stato concesso: uno solo dei due non e'
 *   un collegamento (niente import spacciato per attivo senza token);
 * - la registrazione dell'app Fitbit e il consenso OAuth sono un
 *   intervento specifico di Nicola: finche' mancano, lo stato lo dice
 *   in chiaro e l'import NON viene eseguito (applied=null);
 * - import con endpoint mancanti = parziale DICHIARATO (i campi degli
 *   endpoint assenti restano null nel mapping, mai zero), mai «completo»;
 * - valori scartati dal mapping restano conteggiati e dichiarati;
 * - replay dello stesso lotto = «gia' aggiornato», nessun duplicato.
 */
/** Esito del fetcher server per una finestra: mapping già assemblato + endpoint assenti dichiarati. */
data class FitbitFetchOutcome(
    val mapping: FitbitMappingResult,
    val missingEndpoints: List<String>,
)

object FitbitImport {
    const val IMPORT_LABEL: String = "Importa da Fitbit (ultimi 7 giorni)"
    const val IMPORT_RUNNING_LABEL: String = "Import Fitbit in corso…"
    const val IMPORT_DAYS: Int = 7

    /** Collegata solo con fetcher server configurato E consenso OAuth concesso. */
    fun isConnected(serverConfigured: Boolean, oauthConsentGranted: Boolean): Boolean =
        serverConfigured && oauthConsentGranted

    fun status(serverConfigured: Boolean, oauthConsentGranted: Boolean): SourceStatus =
        SourceStatus(DataSource.FITBIT_SERVER, isConnected(serverConfigured, oauthConsentGranted))

    /** Testo di stato: distingue server non configurato / consenso mancante / collegata. */
    fun statusText(serverConfigured: Boolean, oauthConsentGranted: Boolean): String = when {
        !serverConfigured ->
            "Fetcher server Fitbit non ancora configurato: serve la registrazione dell'app Fitbit (intervento di Nicola)"
        !oauthConsentGranted ->
            "Consenso OAuth Fitbit non ancora concesso: import non eseguito"
        else -> "Collegata"
    }

    /** Finestra import: stesse regole della sync (1..31 giorni, data ISO), ordine crescente. */
    fun windowDates(endIso: String, days: Int = IMPORT_DAYS): List<String> =
        SyncCoordinator.recentDates(endIso, days)

    /**
     * Riepilogo import onesto. [applied] null = import non eseguito
     * (server/consenso): il testo lo dichiara e non conta valori.
     * [missingEndpoints] aggrega gli endpoint assenti di tutti i giorni
     * della finestra: se non vuoto l'import e' parziale dichiarato.
     */
    fun summarize(
        serverConfigured: Boolean,
        oauthConsentGranted: Boolean,
        mapping: FitbitMappingResult,
        missingEndpoints: List<String>,
        applied: ApplyResult?,
    ): String {
        if (applied == null) return statusText(serverConfigured, oauthConsentGranted)
        val partialNote = if (missingEndpoints.isEmpty()) ""
            else " · parziale: ${missingEndpoints.size} endpoint senza payload (campi assenti, mai zero)"
        val rejectedNote = if (mapping.rejected.isEmpty()) ""
            else " · ${mapping.rejected.size} valori scartati fuori range (dichiarati nel mapping)"
        return when {
            mapping.records.isEmpty() && mapping.rejected.isEmpty() && missingEndpoints.isEmpty() ->
                "Fitbit: nessun dato negli ultimi $IMPORT_DAYS giorni, nessun valore scritto"
            applied.inserted == 0 && applied.updated == 0 ->
                "Fitbit: già aggiornato, ${applied.skipped} valori invariati, nessun duplicato$partialNote$rejectedNote"
            else ->
                "Fitbit: ${applied.inserted} valori nuovi, ${applied.updated} aggiornati, ${applied.skipped} invariati$partialNote$rejectedNote"
        }
    }
}
