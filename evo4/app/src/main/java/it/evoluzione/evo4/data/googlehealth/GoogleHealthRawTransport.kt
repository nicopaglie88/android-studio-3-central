package it.evoluzione.evo4.data.googlehealth

/**
 * Trasporto di LETTURA dei grezzi google_health_raw via PostgREST
 * (passo 247, logica pura: costruzione richieste, paginazione,
 * fusione pagine, classificazione esiti — nessuna rete, nessun
 * segreto in codice; l'HTTP vero resta iniettato dai livelli sopra,
 * come per SupabaseRestTransport).
 *
 * Stato onesto del canale (verificato ai passi 241-242 applicando la
 * migrazione via Management API): la tabella public.google_health_raw
 * ha RLS ATTIVA e ZERO policy, quindi e' leggibile SOLO dal service
 * role (il fetcher server che la scrive). Una chiave anon/authenticated
 * lato app riceverebbe un rifiuto (403/42501): per questo qui la
 * lettura NON e' dichiarata collegata ([declaredReadable] = false
 * finche' non esiste un percorso di lettura dedicato: policy RLS per
 * l'utente autenticato oppure endpoint di lettura del fetcher).
 * Questo file prepara tutto cio' che quel percorso richiedera':
 * quando arriva, restano da collegare solo la chiave effettiva e
 * l'esecuzione HTTP, la logica e' gia' provata su host.
 *
 * Regole:
 * - senza chiave per-progetto la richiesta NON viene costruita
 *   (eccezione dichiarata, stesso principio di SupabaseRestRequests);
 * - schema PUBLIC: nessun header Accept-Profile (quello
 *   «evoluzione» di SupabaseRestConfig non si applica a questa
 *   tabella, che sta in public per la migrazione del passo 242);
 * - tipi richiesti solo tra quelli noti (piano app + total-calories
 *   solo-archivio): un tipo sconosciuto e' un errore di
 *   programmazione dichiarato, mai una query inventata;
 * - paginazione limit/offset con ordine stabile
 *   (fetched_at, point_key): la fusione delle pagine valida OGNI
 *   pagina con [GoogleHealthRawStore.parseRows] prima di unirle —
 *   una pagina non-array fa fallire la lettura dichiarandola, mai
 *   «zero righe» finto;
 * - gli esiti HTTP sono classificati in stati dichiarati: il 403 da
 *   RLS e' atteso finche' manca il percorso di lettura e va mostrato
 *   come tale, non come «nessun dato».
 */
data class GoogleHealthRawReadConfig(
    // Lotto 490: i grezzi vivono su Neon (159.908 righe riscontrate
    // dalla linea Migrazione); la Data API Neon e' l'endpoint di
    // default e l'header apikey non viene inviato (vedi headers sotto).
    val baseUrl: String = it.evoluzione.evo4.data.remote.NEON_DATA_API_URL,
    val apiKey: String = "",
    /**
     * Token di accesso dell'utente autenticato Supabase (JWT di
     * sessione), passo 341: con la policy RLS di SOLA LETTURA per il
     * ruolo authenticated (migrazione preparata, NON ancora applicata:
     * serve l'ok di Nicola) la richiesta viaggia come utente, non come
     * anon. Vuoto = nessun utente: la richiesta usa la chiave come
     * Bearer e il giro reale resta rifiutato finche' la policy manca.
     * Il token vive solo in memoria: mai in URL, log o riepiloghi.
     */
    val accessToken: String = "",
) {
    /** Chiave presente: condizione necessaria, NON sufficiente (vedi RLS sopra). */
    val isConfigured: Boolean get() = apiKey.isNotBlank()

    /** Utente autenticato presente: richiesto dalla policy di lettura preparata. */
    val isAuthenticated: Boolean get() = accessToken.isNotBlank()
}

data class GoogleHealthRawRequest(val url: String, val headers: Map<String, String>)

enum class GoogleHealthRawReadState {
    OK,
    NOT_CONFIGURED,
    ACCESS_DENIED_RLS,
    TABLE_MISSING,
    HTTP_ERROR,
    NETWORK_ERROR,
}

data class GoogleHealthRawReadFailure(
    val state: GoogleHealthRawReadState,
    val httpStatus: Int?,
    val detail: String,
)

object GoogleHealthRawTransport {

    /** Etichetta del pulsante di import dai grezzi in Evoluzione (passo 249). */
    const val RAW_IMPORT_LABEL: String = "Importa dai grezzi Google Health (ultimi 7 giorni)"

    /** Etichetta mentre il giro di lettura grezzi e' in corso (passo 249). */
    const val RAW_IMPORT_RUNNING_LABEL: String = "Lettura grezzi Google Health in corso…"

    /** Etichetta della sincronizzazione storica completa dai grezzi (passo 353). */
    const val RAW_HISTORY_LABEL: String = "Sincronizza storico dai grezzi (da ottobre 2026)"

    /** Dimensione pagina PostgREST: allineata al max-rows tipico del progetto. */
    const val PAGE_SIZE: Int = 1000

    /** Tetto pagine per giro di lettura: oltre, la lettura si dichiara troncata. */
    const val MAX_PAGES: Int = 50

    /** Tipi che il fetcher puo' archiviare: piano app + solo-archivio dichiarati. */
    val KNOWN_TYPES: List<String> = GoogleHealthApiPlan.DATA_TYPES + listOf("total-calories")

    /**
     * La lettura da app NON e' dichiarabile collegata oggi: RLS senza
     * policy = solo service role. Resta false finche' un percorso di
     * lettura dedicato non viene creato e provato con una lettura
     * reale (stessa regola di GoogleHealthImport.status: mai stati
     * dichiarati senza lettura).
     */
    fun declaredReadable(): Boolean = false

    /** Testo onesto per Evoluzione/Impostazioni sullo stato di questo canale. */
    fun readinessText(config: GoogleHealthRawReadConfig): String = when {
        !config.isConfigured ->
            "Google Health (grezzi): chiave per-progetto assente, lettura non collegata"
        !config.isAuthenticated ->
            "Google Health (grezzi): chiave presente ma nessun utente autenticato: " +
                "la policy di lettura preparata richiede il ruolo authenticated; " +
                "lettura non dichiarata collegata"
        else ->
            "Google Health (grezzi): chiave e utente autenticato presenti, policy RLS di " +
                "sola lettura applicata e verificata (2026-12-23); lettura non dichiarata " +
                "finche' il giro di lettura reale dall'app non riesce: usa " +
                "«Importa dai grezzi» o la sincronizzazione dello storico"
    }

    /**
     * Richiesta PostgREST per una pagina di grezzi. [dataTypes] null =
     * tutti i tipi noti; [fetchedAfterIso] null = dall'inizio
     * dell'archivio. Input fuori dominio = eccezione dichiarata.
     */
    fun rawRowsRequest(
        config: GoogleHealthRawReadConfig,
        dataTypes: List<String>? = null,
        fetchedAfterIso: String? = null,
        offset: Int = 0,
        limit: Int = PAGE_SIZE,
    ): GoogleHealthRawRequest {
        require(config.isConfigured) { "Chiave per-progetto assente: lettura grezzi non collegata" }
        require(offset >= 0) { "Offset negativo: $offset" }
        require(limit in 1..PAGE_SIZE) { "Limite pagina fuori range: $limit" }
        if (dataTypes != null) {
            require(dataTypes.isNotEmpty()) { "Filtro tipi vuoto: usare null per tutti i tipi" }
            val unknown = dataTypes.filter { it !in KNOWN_TYPES }
            require(unknown.isEmpty()) { "Tipi grezzi sconosciuti: ${unknown.joinToString(", ")}" }
        }
        if (fetchedAfterIso != null) {
            require(fetchedAfterIso.matches(Regex("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}.*"))) {
                "fetched_at non ISO: $fetchedAfterIso"
            }
        }
        val base = config.baseUrl.trimEnd('/')
        val url = buildString {
            append("$base/google_health_raw?select=data_type,point_key,payload,fetched_at")
            append("&order=fetched_at.asc,point_key.asc")
            if (dataTypes != null) append("&data_type=in.(${dataTypes.joinToString(",")})")
            if (fetchedAfterIso != null) append("&fetched_at=gte.$fetchedAfterIso")
            append("&limit=$limit&offset=$offset")
        }
        val rawHeaders = linkedMapOf<String, String>()
        // Lotto 490: su Neon nessun header apikey (la Data API usa
        // solo il JWT dell'utente, ruolo authenticated con grant
        // verificati su public.google_health_raw).
        if (!config.baseUrl.contains("neon.tech") && config.apiKey.isNotBlank()) {
            rawHeaders["apikey"] = config.apiKey
        }
        // Con utente autenticato il Bearer e' il SUO token (ruolo
        // authenticated della policy); senza, la chiave storica.
        rawHeaders["Authorization"] = "Bearer ${config.accessToken.ifBlank { config.apiKey }}"
        rawHeaders["Accept"] = "application/json"
        // Nessun Accept-Profile: la tabella e' nello schema public.
        return GoogleHealthRawRequest(url = url, headers = rawHeaders)
    }

    /**
     * Offset della pagina successiva, o null se la pagina corrente e'
     * l'ultima (righe < limite) o se si e' raggiunto il tetto pagine:
     * in quel caso la lettura va dichiarata troncata da chi chiama
     * (confrontare pagesFetched con [MAX_PAGES]).
     */
    fun nextOffset(rowsInPage: Int, offset: Int, limit: Int): Int? {
        require(rowsInPage >= 0 && offset >= 0 && limit >= 1) { "Paginazione non valida" }
        if (rowsInPage < limit) return null
        val pagesFetched = offset / limit + 1
        if (pagesFetched >= MAX_PAGES) return null
        return offset + limit
    }

    /** True se il giro si e' fermato per il tetto pagine con una pagina piena: dati oltre il tetto restano non letti, da dichiarare. */
    fun isTruncated(rowsInLastPage: Int, offsetOfLastPage: Int, limit: Int): Boolean =
        rowsInLastPage >= limit && (offsetOfLastPage / limit + 1) >= MAX_PAGES

    /**
     * Fonde le pagine PostgREST in un unico array JSON di righe,
     * pronto per [GoogleHealthRawImport.build]. Ogni pagina viene
     * prima validata con [GoogleHealthRawStore.parseRows]: una
     * pagina malformata fa fallire la fusione con l'eccezione del
     * lettore, mai assorbita in silenzio.
     */
    fun mergePages(pages: List<String>): String {
        val bodies = mutableListOf<String>()
        for (page in pages) {
            GoogleHealthRawStore.parseRows(page) // validazione: solleva se non e' un array di righe
            val trimmed = page.trim()
            val inner = trimmed.removePrefix("[").removeSuffix("]").trim()
            if (inner.isNotEmpty()) bodies += inner
        }
        return bodies.joinToString(",", "[", "]")
    }

    /**
     * Classifica l'esito HTTP di un tentativo di lettura. [httpStatus]
     * null = la richiesta non ha avuto risposta (rete): stato
     * dichiarato NETWORK_ERROR, mai confuso con «archivio vuoto».
     */
    fun classifyHttp(httpStatus: Int?, responseBody: String?): GoogleHealthRawReadFailure? {
        if (httpStatus != null && httpStatus in 200..299) return null
        val bodyNote = responseBody?.take(120)?.takeIf { it.isNotBlank() }?.let { ": $it" } ?: ""
        return when {
            httpStatus == null -> GoogleHealthRawReadFailure(
                GoogleHealthRawReadState.NETWORK_ERROR, null,
                "Nessuna risposta dal server (rete)$bodyNote",
            )
            httpStatus == 401 || httpStatus == 403 -> GoogleHealthRawReadFailure(
                GoogleHealthRawReadState.ACCESS_DENIED_RLS, httpStatus,
                "Lettura rifiutata (HTTP $httpStatus): archivio grezzi leggibile solo dal service role, " +
                    "percorso di lettura dedicato mancante$bodyNote",
            )
            httpStatus == 404 -> GoogleHealthRawReadFailure(
                GoogleHealthRawReadState.TABLE_MISSING, httpStatus,
                "Tabella google_health_raw non trovata (HTTP 404)$bodyNote",
            )
            else -> GoogleHealthRawReadFailure(
                GoogleHealthRawReadState.HTTP_ERROR, httpStatus,
                "Errore HTTP $httpStatus nella lettura grezzi$bodyNote",
            )
        }
    }
}
