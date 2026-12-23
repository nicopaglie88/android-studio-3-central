package it.evoluzione.evo4.data.googlehealth

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Esecutore di UNA pagina grezza: riceve la richiesta costruita da
 * [GoogleHealthRawTransport] e restituisce status + corpo SENZA
 * sollevare per gli errori HTTP (il corpo errore viaggia nell'esito,
 * la classificazione resta alla sessione). Iniettato come [HttpGet]
 * di SupabaseRestTransport: su Android l'implementazione e'
 * [HttpUrlConnectionRawPageFetcher], nei test host un falso con
 * risposte reali.
 */
fun interface GoogleHealthRawPageFetcher {
    fun fetch(request: GoogleHealthRawRequest): GoogleHealthRawPageOutcome
}

/**
 * Fetcher di produzione via HttpURLConnection (nessuna dipendenza
 * nuova): gli errori HTTP non sollevano (status + error stream
 * nell'esito, cosi' il 403 da RLS viene classificato e mostrato come
 * tale, mai come «archivio vuoto»); un errore di rete (IOException)
 * diventa un esito a status nullo, che la sessione dichiara
 * NETWORK_ERROR.
 */
object HttpUrlConnectionRawPageFetcher : GoogleHealthRawPageFetcher {
    override fun fetch(request: GoogleHealthRawRequest): GoogleHealthRawPageOutcome {
        var connection: HttpURLConnection? = null
        return try {
            @Suppress("DEPRECATION")
            connection = (URL(request.url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 30_000
                request.headers.forEach { (name, value) -> setRequestProperty(name, value) }
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            GoogleHealthRawPageOutcome(status, body)
        } catch (e: IOException) {
            GoogleHealthRawPageOutcome(null, null)
        } finally {
            connection?.disconnect()
        }
    }
}

/**
 * Client di lettura grezzi (passo 249): segue la paginazione
 * dichiarata di [GoogleHealthRawTransport] eseguendo le pagine via
 * [GoogleHealthRawPageFetcher] e restituisce gli esiti grezzi pagina
 * per pagina a [GoogleHealthRawReadSession], unico punto di
 * classificazione/riepilogo.
 *
 * Onesta':
 * - senza chiave per-progetto NON parte nessuna richiesta: il giro
 *   restituisce lista vuota e la sessione dichiara NOT_CONFIGURED
 *   (il gate e' della sessione, qui non si aggira);
 * - un esito di fallimento (classificato dalla sessione/trasporto)
 *   o una pagina malformata chiudono la paginazione: le pagine
 *   raccolte vengono comunque consegnate alla sessione, che
 *   dichiara il fallimento — mai pagine inventate oltre il guasto;
 * - resilienza per-pagina (passo 415): un fallimento TRANSITORIO
 *   (rete senza risposta o 5xx) viene ritentato sulla stessa pagina
 *   fino a [GoogleHealthRawPageRetry.MAX_ATTEMPTS] tentativi con
 *   attese crescenti, senza rileggere le pagine gia' arrivate
 *   (progresso conservato nel giro); i rifiuti definitivi
 *   (401/403/404/altri 4xx) non vengono ritentati qui — il 401 lo
 *   gestisce il rinnovo del passo 414 un livello sopra;
 * - questo client NON dichiara mai la fonte collegata e NON
 *   persiste: lettura soltanto (persistenza = ViewModel via
 *   EvoRepository.applyGoogleHealth, solo su giro OK).
 *
 * Stato di collaudo: la LOGICA di paginazione e' provata su host con
 * un fetcher falso che serve pagine reali dagli URL costruiti
 * (GoogleHealthRawHttpClientCheck); l'esecuzione HTTP vera NON e'
 * provabile nella sandbox di sviluppo (connessioni TCP dirette
 * bloccate dall'ambiente, verificato il 2026-12-22) e su Android
 * resta da collaudare sul dispositivo, insieme al percorso di
 * lettura dedicato (RLS senza policy: vedi readinessText).
 */
class GoogleHealthRawHttpClient(
    private val config: GoogleHealthRawReadConfig,
    private val pageSize: Int = GoogleHealthRawTransport.PAGE_SIZE,
    private val pageFetcher: GoogleHealthRawPageFetcher = HttpUrlConnectionRawPageFetcher,
    /** Attesa tra ritentativi (passo 415): reale su Android, registrata nei test host. */
    private val sleeper: (Long) -> Unit = { Thread.sleep(it) },
) {
    init {
        require(pageSize in 1..GoogleHealthRawTransport.PAGE_SIZE) { "Dimensione pagina fuori range: $pageSize" }
    }

    /**
     * Esegue UN giro di paginazione e restituisce gli esiti per
     * pagina, in ordine. [startPage] (passo 417) e' l'indice 0-based
     * della pagina da cui partire: 0 = giro intero; >0 = RIPRESA da
     * un giro parziale (vedi GoogleHealthRawResumePlan) — le pagine
     * precedenti non vengono rilette. Il tetto MAX_PAGES del
     * trasporto conta le pagine assolute (offset/limit), quindi una
     * ripresa ha a disposizione le pagine residue fino al tetto.
     */
    fun fetchAllPages(startPage: Int = 0): List<GoogleHealthRawPageOutcome> {
        require(startPage >= 0) { "Pagina di partenza negativa: $startPage" }
        if (!config.isConfigured) return emptyList()
        val outcomes = mutableListOf<GoogleHealthRawPageOutcome>()
        var offset = startPage * pageSize
        while (true) {
            val request = GoogleHealthRawTransport.rawRowsRequest(
                config, offset = offset, limit = pageSize)
            // Passo 415: ritentativi per-pagina sugli esiti transitori
            // (rete/5xx); le pagine gia' raccolte restano, si riprova
            // solo questa. Esito definitivo o tetto raggiunto: l'esito
            // (anche fallito) va alla sessione, che lo dichiara.
            var attemptsUsed = 1
            var outcome = pageFetcher.fetch(request)
            while (GoogleHealthRawPageRetry.shouldRetry(outcome.httpStatus, attemptsUsed)) {
                sleeper(GoogleHealthRawPageRetry.retryDelayMs(attemptsUsed))
                outcome = pageFetcher.fetch(request)
                attemptsUsed++
            }
            outcomes += outcome
            if (GoogleHealthRawTransport.classifyHttp(outcome.httpStatus, outcome.body) != null) break
            val rows = try {
                val parsed = GoogleHealthRawStore.parseRows(outcome.body ?: "")
                parsed.rows.size + parsed.rejectedRows.size
            } catch (e: Exception) {
                break // pagina malformata: la sessione la dichiara, non si pagina oltre
            }
            val next = GoogleHealthRawTransport.nextOffset(rows, offset, pageSize) ?: break
            offset = next
        }
        return outcomes
    }

    /** Giro completo: paginazione + valutazione dichiarata della sessione. */
    fun read(dates: List<String>): GoogleHealthRawReadResult =
        GoogleHealthRawReadSession.evaluate(config, fetchAllPages(), dates)

    /**
     * Giro con RIPRESA (passo 417): se [resumeFrom] e' un esito
     * parziale coerente (passo 416), la paginazione parte dalla
     * pagina del fallimento e l'esito viene ricondotto alle pagine
     * assolute (pagesUsed/failedPage includono le pagine gia'
     * conservate) col testo di ripresa dichiarato in testa al
     * riepilogo; la build del giro ripreso contiene SOLO le pagine
     * nuove (la persistenza idempotente del chiamante unisce il
     * resto, senza duplicati). Senza ripresa possibile, equivale a
     * [read]: mai una ripresa presunta.
     */
    fun read(dates: List<String>, resumeFrom: GoogleHealthRawReadResult?): GoogleHealthRawReadResult {
        val startPage = GoogleHealthRawResumePlan.resumeStartPage(resumeFrom) ?: return read(dates)
        val segment = GoogleHealthRawReadSession.evaluate(config, fetchAllPages(startPage), dates)
        val prefix = GoogleHealthRawResumePlan.resumeSummary(startPage, resumeFrom!!.pagesUsed)
        return segment.copy(
            pagesUsed = startPage + segment.pagesUsed,
            failedPage = segment.failedPage?.plus(startPage),
            summary = if (segment.partial || segment.state == GoogleHealthRawReadState.OK) {
                "$prefix · ${segment.summary}"
            } else {
                "$prefix · lettura interrotta di nuovo: ${segment.summary}"
            },
        )
    }
}
