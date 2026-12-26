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

    /**
     * Fetcher server VERIFICATO sul backend (passo 415, correzione
     * dello stato stantio visto in Evoluzione sulla EVO4-723 il
     * 2026-12-23: «non ancora configurato: serve il progetto Google
     * Cloud (intervento di Nicola)» era FALSO). Fatti verificati da
     * Muse lato server il 2026-12-22 (stato fetcher in
     * hidden_files/fetcher-state.md): Edge Function
     * `google-health-fetcher` ACTIVE (versione 2) sul progetto
     * Supabase evoluzione-database, webhook `evofetcher` ACTIVE,
     * prima lettura reale completata e verificata (passi, distanza,
     * sonno, calorie, FC a riposo, HRV, SpO2, peso). «Verificato»
     * dice che il fetcher ESISTE e ha letto dati veri; che stia
     * leggendo ADESSO lo dichiara solo l'archivio grezzi (giro di
     * lettura reale), mai questa costante.
     */
    const val SERVER_FETCHER_VERIFIED: Boolean = true

    /**
     * Consenso OAuth Google VERIFICATO (passo 415): concesso da
     * Nicola il 2026-12-22 05:27, refresh token custodito come secret
     * Supabase del fetcher (mai in app), letture reali completate lo
     * stesso giorno. Il consenso in modalita' test Google scade e il
     * fetcher lo riverifica a ogni giro lato server: se un giro reale
     * dichiara dati vecchi o assenti, e' il giro a parlare, non
     * questa costante.
     */
    const val OAUTH_CONSENT_VERIFIED: Boolean = true

    /** Collegata solo con fetcher server configurato E consenso OAuth Google concesso. */
    fun isConnected(serverConfigured: Boolean, oauthConsentGranted: Boolean): Boolean =
        serverConfigured && oauthConsentGranted

    /** Stato fonte per il catalogo Evoluzione (passo 239: voce Google Health, non piu' Fitbit legacy). */
    fun status(serverConfigured: Boolean, oauthConsentGranted: Boolean): SourceStatus =
        SourceStatus(DataSource.GOOGLE_HEALTH, isConnected(serverConfigured, oauthConsentGranted))

    /**
     * Testo di stato: distingue fetcher non attivo / consenso mancante /
     * collegata. Lotto 629 (audit ottimizzazioni 2026-12-26, voce 1 —
     * residuo testi Fonti): il ramo «server non attivo» NON attribuisce
     * piu' la causa a un «progetto Google Cloud da creare» o a un
     * «intervento di Nicola»: quel progetto esiste dal 2026-12-22 e il
     * testo vecchio, se mai fosse comparso, avrebbe dichiarato il falso.
     * Lo stato dichiara solo l'effetto visibile: i dati non arrivano.
     */
    fun statusText(serverConfigured: Boolean, oauthConsentGranted: Boolean): String = when {
        !serverConfigured ->
            "Fetcher server Google Health non attivo: i dati non arrivano dal server"
        !oauthConsentGranted ->
            "Consenso OAuth Google non ancora concesso: import non eseguito"
        else -> "Collegata"
    }

    /**
     * Stato con l'ULTIMA LETTURA GREZZI REALE (passo 470, stati onesti
     * fetcher): «Collegata» da sola dice solo che fetcher e consenso
     * sono verificati (passo 415), non che i dati siano freschi. Se in
     * questa sessione un giro grezzi ha portato un istante reale
     * (latestFetchedAtIso dell'archivio), lo stato lo dichiara; se
     * nessun giro e' ancora avvenuto, lo stato dichiara che la
     * freschezza NON e' presunta, mai un'ora inventata. Prerequisiti
     * mancanti: testo invariato di [statusText].
     */
    fun statusTextWithLastRaw(
        serverConfigured: Boolean,
        oauthConsentGranted: Boolean,
        latestFetchedAtIso: String?,
    ): String {
        if (!isConnected(serverConfigured, oauthConsentGranted)) {
            return statusText(serverConfigured, oauthConsentGranted)
        }
        val latest = latestFetchedAtIso?.trim()?.takeIf { it.isNotEmpty() }
        return if (latest == null) {
            // Lotto 629: niente formule interne («freschezza non
            // presunta», «lettura grezzi») in una pagina utente: si
            // dice la stessa cosa con parole semplici.
            "Collegata — nessun aggiornamento dati ancora visto in questa sessione: l'ora dell'ultimo dato non è nota"
        } else {
            "Collegata — ultimo aggiornamento dati: $latest"
        }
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
        if (applied == null) {
            // Passo 415: collegata ma import diretto non eseguito da
            // questa azione (il fetcher vive lato server): i dati
            // arrivano dall'archivio grezzi letto in app, non si
            // spaccia un «Collegata» per un import avvenuto.
            if (isConnected(serverConfigured, oauthConsentGranted)) {
                // Lotto 629: «archivio grezzi / lettura grezzi» e'
                // gergo interno; in pagina utente: archivio sul server.
                return "Fetcher server Google Health attivo: i dati arrivano in app " +
                    "dall'archivio sul server; " +
                    "da questa azione nessun import diretto"
            }
            return statusText(serverConfigured, oauthConsentGranted)
        }
        // Lotto 629: note parziale/scartati in parole semplici (niente
        // «payload», «mapping», «fuori range» in pagina utente); il
        // significato resta identico: campi vuoti mai contati come zero.
        val partialNote = if (missingDataTypes.isEmpty()) ""
            else " · parziale: ${missingDataTypes.size} tipi di dato non arrivati (restano vuoti, mai contati come zero)"
        val rejectedNote = if (mapping.rejected.isEmpty()) ""
            else " · ${mapping.rejected.size} valori fuori intervallo scartati"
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
