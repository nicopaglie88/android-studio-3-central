package it.evoluzione.evo4.data.googlehealth

/**
 * Orchestrazione pura di UN giro di lettura grezzi (passo 248):
 * prende gli esiti HTTP delle pagine PostgREST gia' ottenute dal
 * livello di trasporto (iniettato, fuori da qui) e li riduce a un
 * risultato dichiarato: classificazione onesta dei fallimenti,
 * fusione validata delle pagine, ponte grezzi -> import e riepilogo.
 *
 * Onesta':
 * - senza chiave per-progetto il giro NON parte: stato
 *   NOT_CONFIGURED, nessuna pagina viene nemmeno guardata;
 * - un fallimento HTTP su QUALSIASI pagina fa fallire il giro con
 *   quello stato (403 RLS atteso finche' manca il percorso di
 *   lettura dedicato): mai «archivio vuoto» per un rifiuto;
 * - una pagina malformata fa fallire il giro dichiarandola
 *   (HTTP_ERROR con dettaglio), mai assorbita in silenzio;
 * - tetto pagine raggiunto con pagina piena = lettura TRONCATA
 *   dichiarata nel riepilogo: i dati oltre il tetto restano non
 *   letti e il riepilogo non spaccia il giro per completo;
 * - anche un giro riuscito NON dichiara la fonte «collegata»:
 *   quello resta GoogleHealthImport.status (fetcher + consenso);
 *   qui [GoogleHealthRawReadResult.sourceConnectedDeclared] e'
 *   sempre false, e la persistenza non viene eseguita da questo
 *   livello (applied=null nel riepilogo del ponte).
 */
data class GoogleHealthRawPageOutcome(val httpStatus: Int?, val body: String?)

data class GoogleHealthRawReadResult(
    val state: GoogleHealthRawReadState,
    val failure: GoogleHealthRawReadFailure?,
    val build: GoogleHealthRawImportBuild?,
    val pagesUsed: Int,
    val truncated: Boolean,
    val summary: String,
    /** Sempre false: un giro di lettura non e' un collegamento fonte (vedi file). */
    val sourceConnectedDeclared: Boolean = false,
)

object GoogleHealthRawReadSession {

    fun evaluate(
        config: GoogleHealthRawReadConfig,
        pages: List<GoogleHealthRawPageOutcome>,
        dates: List<String>,
    ): GoogleHealthRawReadResult {
        if (!config.isConfigured) {
            return GoogleHealthRawReadResult(
                state = GoogleHealthRawReadState.NOT_CONFIGURED,
                failure = GoogleHealthRawReadFailure(
                    GoogleHealthRawReadState.NOT_CONFIGURED, null,
                    "Chiave per-progetto assente: lettura grezzi non collegata",
                ),
                build = null, pagesUsed = 0, truncated = false,
                summary = GoogleHealthRawTransport.readinessText(config),
            )
        }
        if (pages.isEmpty()) {
            val failure = GoogleHealthRawReadFailure(
                GoogleHealthRawReadState.NETWORK_ERROR, null,
                "Nessuna pagina ricevuta: il giro di lettura non ha avuto risposta",
            )
            return GoogleHealthRawReadResult(
                GoogleHealthRawReadState.NETWORK_ERROR, failure, null, 0, false, failure.detail)
        }
        val bodies = mutableListOf<String>()
        var rowsInLastPage = 0
        for ((index, page) in pages.withIndex()) {
            val failure = GoogleHealthRawTransport.classifyHttp(page.httpStatus, page.body)
            if (failure != null) {
                return GoogleHealthRawReadResult(
                    failure.state, failure, null, index, false,
                    "Lettura grezzi interrotta alla pagina ${index + 1}: ${failure.detail}")
            }
            val body = page.body ?: ""
            rowsInLastPage = try {
                GoogleHealthRawStore.parseRows(body).rows.size +
                    GoogleHealthRawStore.parseRows(body).rejectedRows.size
            } catch (e: Exception) {
                val malformed = GoogleHealthRawReadFailure(
                    GoogleHealthRawReadState.HTTP_ERROR, page.httpStatus,
                    "Pagina ${index + 1} malformata: ${e.message}",
                )
                return GoogleHealthRawReadResult(
                    GoogleHealthRawReadState.HTTP_ERROR, malformed, null, index, false,
                    "Lettura grezzi interrotta: ${malformed.detail}")
            }
            bodies += body
        }
        val offsetOfLast = (pages.size - 1) * GoogleHealthRawTransport.PAGE_SIZE
        val truncated = GoogleHealthRawTransport.isTruncated(
            rowsInLastPage, offsetOfLast, GoogleHealthRawTransport.PAGE_SIZE)
        val merged = GoogleHealthRawTransport.mergePages(bodies)
        val build = GoogleHealthRawImport.build(merged, dates)
        val base = GoogleHealthRawImport.summarize(build, applied = null)
        val summary = if (truncated) {
            "$base · lettura troncata al tetto di ${GoogleHealthRawTransport.MAX_PAGES} pagine: dati oltre il tetto non letti"
        } else {
            base
        }
        return GoogleHealthRawReadResult(
            state = GoogleHealthRawReadState.OK,
            failure = null,
            build = build,
            pagesUsed = pages.size,
            truncated = truncated,
            summary = summary,
        )
    }
}
