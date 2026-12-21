package it.evoluzione.evo4.data.googlehealth

import it.evoluzione.evo4.data.sync.ApplyResult
import it.evoluzione.evo4.data.sync.SyncCoordinator
import it.evoluzione.evo4.evoluzione.DataSource
import it.evoluzione.evo4.evoluzione.SourceStatus

/**
 * Orchestrazione import Google Health lato dati (passo 236, logica
 * pura): stato fonte, finestra, testo onesto e riepilogo. Il fetcher
 * server (Supabase Edge Function, lotto successivo) scarichera' i
 * payload con [GoogleHealthApiPlan], li archivera' GREZZI su Supabase,
 * [GoogleHealthPayloadParsing] li assemblera', [GoogleHealthMapping]
 * li tradurra' e la persistenza avverra' con la stessa idempotenza del
 * SyncEngine; qui vive SOLO la decisione di stato/testo, verificabile
 * su host senza rete, token o dispositivo.
 *
 * Onesta':
 * - fonte «Collegata» SOLO se il fetcher server e' configurato E il
 *   consenso OAuth Google di Nicola e' stato concesso: uno solo dei due
 *   non e' un collegamento (niente import spacciato per attivo);
 * - progetto Google Cloud e consenso OAuth sono un intervento specifico
 *   di Nicola, da chiedere UNA volta quando il lotto fetcher e' pronto:
 *   finche' mancano, lo stato lo dice in chiaro e l'import NON viene
 *   eseguito (applied=null);
 * - in modalita' test Google il consenso scade in fretta (token di
 *   aggiornamento ~7 giorni): uno stato «collegata» passato non
 *   garantisce il consenso oggi, il fetcher deve riverificarlo a ogni
 *   giro e dichiarare la scadenza, mai fingere una sync riuscita;
 * - import con tipi dato mancanti = parziale DICHIARATO (i campi dei
 *   tipi assenti restano null nel mapping, mai zero);
 * - valori scartati dal mapping restano conteggiati e dichiarati;
 * - replay dello stesso lotto = «gia' aggiornato», nessun duplicato.
 *
 * Nota (passo 239): la voce di catalogo in Evoluzione (enum DataSource)
 * e' passata a Google Health: GOOGLE_HEALTH sostituisce FITBIT_SERVER,
 * il ViewModel usa [status]/[statusText]/[summarize] di questo oggetto e
 * la persistenza passa da EvoRepository.applyGoogleHealth. Il pacchetto
 * data/fitbit resta solo come riferimento storico (API spenta il
 * 2026-11-02), non e' piu' cablato in Evoluzione.
 */
/** Esito del fetcher server per una finestra: mapping già assemblato + tipi assenti dichiarati. */
data class GoogleHealthFetchOutcome(
    val mapping: GoogleHealthMappingResult,
    val missingDataTypes: List<String>,
)

object GoogleHealthImport {
    const val IMPORT_LABEL: String = "Importa da Google Health (ultimi 7 giorni)"
    const val IMPORT_RUNNING_LABEL: String = "Import Google Health in corso…"
    const val IMPORT_DAYS: Int = 7

    /** Collegata solo con fetcher server configurato E consenso OAuth Google concesso. */
    fun isConnected(serverConfigured: Boolean, oauthConsentGranted: Boolean): Boolean =
        serverConfigured && oauthConsentGranted

    /** Stato fonte per il catalogo Evoluzione (passo 239: voce Google Health, non piu' Fitbit legacy). */
    fun status(serverConfigured: Boolean, oauthConsentGranted: Boolean): SourceStatus =
        SourceStatus(DataSource.GOOGLE_HEALTH, isConnected(serverConfigured, oauthConsentGranted))

    /** Testo di stato: distingue fetcher non configurato / consenso mancante / collegata. */
    fun statusText(serverConfigured: Boolean, oauthConsentGranted: Boolean): String = when {
        !serverConfigured ->
            "Fetcher server Google Health non ancora configurato: serve il progetto Google Cloud (intervento di Nicola)"
        !oauthConsentGranted ->
            "Consenso OAuth Google non ancora concesso: import non eseguito"
        else -> "Collegata"
    }

    /** Finestra import: stesse regole della sync (1..31 giorni, data ISO), ordine crescente. */
    fun windowDates(endIso: String, days: Int = IMPORT_DAYS): List<String> =
        SyncCoordinator.recentDates(endIso, days)

    /**
     * Riepilogo import onesto. [applied] null = import non eseguito
     * (server/consenso): il testo lo dichiara e non conta valori.
     * [missingDataTypes] aggrega i tipi assenti di tutti i giorni della
     * finestra: se non vuoto l'import e' parziale dichiarato.
     */
    fun summarize(
        serverConfigured: Boolean,
        oauthConsentGranted: Boolean,
        mapping: GoogleHealthMappingResult,
        missingDataTypes: List<String>,
        applied: ApplyResult?,
    ): String {
        if (applied == null) return statusText(serverConfigured, oauthConsentGranted)
        val partialNote = if (missingDataTypes.isEmpty()) ""
            else " · parziale: ${missingDataTypes.size} tipi dato senza payload (campi assenti, mai zero)"
        val rejectedNote = if (mapping.rejected.isEmpty()) ""
            else " · ${mapping.rejected.size} valori scartati fuori range (dichiarati nel mapping)"
        return when {
            mapping.records.isEmpty() && mapping.rejected.isEmpty() && missingDataTypes.isEmpty() ->
                "Google Health: nessun dato negli ultimi $IMPORT_DAYS giorni, nessun valore scritto"
            applied.inserted == 0 && applied.updated == 0 ->
                "Google Health: già aggiornato, ${applied.skipped} valori invariati, nessun duplicato$partialNote$rejectedNote"
            else ->
                "Google Health: ${applied.inserted} valori nuovi, ${applied.updated} aggiornati, ${applied.skipped} invariati$partialNote$rejectedNote"
        }
    }
}
