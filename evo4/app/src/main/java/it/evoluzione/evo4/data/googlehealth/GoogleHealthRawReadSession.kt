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
 *   dal passo 416, se pagine valide sono gia' state lette, la
 *   build di QUELLE pagine accompagna l'esito come giro PARZIALE
 *   dichiarato (progresso conservato, mai giro completo presunto);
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
    /** Passo 416: giro parziale — pagine valide lette prima del fallimento, build presente ma giro NON completo. */
    val partial: Boolean = false,
    /** Passo 416: pagina (1-based) in cui il giro si e' interrotto, se parziale. */
    val failedPage: Int? = null,
    /** Sempre false: un giro di lettura non e' un collegamento fonte (vedi file). */
    val sourceConnectedDeclared: Boolean = false,
)

object GoogleHealthRawReadSession {

    /** Passo 416: testo onesto del giro parziale (pagine conservate + pagina del fallimento). */
    fun partialSummary(pagesRead: Int, failedPage: Int, detail: String): String =
        "Lettura grezzi PARZIALE: $pagesRead pagine lette e conservate, " +
            "interrotta alla pagina $failedPage: $detail — " +
            "i dati delle pagine lette sono utilizzabili, il resto resta non letto"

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
        // Passo 416: progresso parziale conservato — se il giro si
        // interrompe DOPO almeno una pagina valida, le pagine lette
        // producono comunque la build (persistibile, idempotente) e
        // l'esito dichiara «parziale» con pagina del fallimento: mai
        // piu' tutto-o-niente come prima del passo 365 per i pasti.
        // Fallimento alla prima pagina = nessun progresso, esito
        // invariato (build nulla).
        fun partialOrFailure(
            failure: GoogleHealthRawReadFailure, index: Int,
        ): GoogleHealthRawReadResult {
            if (index == 0 || bodies.isEmpty()) {
                return GoogleHealthRawReadResult(
                    failure.state, failure, null, index, false,
                    "Lettura grezzi interrotta alla pagina ${index + 1}: ${failure.detail}")
            }
            val partialBuild = GoogleHealthRawImport.build(
                GoogleHealthRawTransport.mergePages(bodies), dates)
            return GoogleHealthRawReadResult(
                state = failure.state, failure = failure, build = partialBuild,
                pagesUsed = index, truncated = false,
                summary = partialSummary(index, index + 1, failure.detail),
                partial = true, failedPage = index + 1,
            )
        }
        for ((index, page) in pages.withIndex()) {
            val failure = GoogleHealthRawTransport.classifyHttp(page.httpStatus, page.body)
            if (failure != null) {
                return partialOrFailure(failure, index)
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
                return partialOrFailure(malformed, index)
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

/**
 * Piano di RIPRESA del giro grezzi (passo 417, fronte 1): chiude il
 * requisito «ripresa» della correzione sync (passo 365 per i pasti):
 * dopo un giro PARZIALE (passo 416) il giro successivo non riparte
 * dalla prima pagina ma dalla pagina del fallimento — le pagine gia'
 * lette e persistite non vengono rilette (niente duplicati anche
 * perche' la persistenza e' idempotente). Logica pura:
 * - ripresa possibile SOLO da un esito parziale coerente
 *   (partial=true, failedPage presente, pagesUsed = failedPage-1,
 *   almeno una pagina conservata); giro OK, fallimento alla prima
 *   pagina o esito incoerente = nessuna ripresa (null): il giro
 *   riparte da zero, mai una ripresa presunta;
 * - la ripresa vale a parita' di dimensione pagina tra i due giri
 *   (stesso client): l'indice pagina e' 0-based, la pagina del
 *   fallimento dichiarata e' 1-based.
 */
object GoogleHealthRawResumePlan {

    /** Indice 0-based della pagina da cui riprendere, o null se non si riprende. */
    fun resumeStartPage(previous: GoogleHealthRawReadResult?): Int? {
        if (previous == null || !previous.partial) return null
        val failed = previous.failedPage ?: return null
        if (previous.pagesUsed <= 0 || previous.pagesUsed != failed - 1) return null
        return failed - 1
    }

    /** Testo onesto della ripresa dichiarata nel riepilogo del giro ripreso. */
    fun resumeSummary(startPage: Int, previousPages: Int): String =
        "Ripresa grezzi dalla pagina ${startPage + 1}: $previousPages pagine gia' lette " +
            "e conservate dal giro parziale precedente non vengono rilette"
}
