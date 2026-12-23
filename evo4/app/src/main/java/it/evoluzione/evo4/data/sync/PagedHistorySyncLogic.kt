package it.evoluzione.evo4.data.sync

/**
 * Logica PURA della sync storico PAGINATA e resiliente (passo 365,
 * correzione da collaudo reale di Nicola 2026-12-23 15:38: la sync dello
 * storico pasti in un'unica richiesta andava in timeout sulla rete lato
 * app del telefono — «Sync storico non riuscita (timeout): catalogo dai
 * dati gia' sul telefono (0 alimenti)» su EVO4-674).
 *
 * Regole dichiarate:
 * - pagine PICCOLE via limit/offset PostgREST ([PAGE_SIZE] pasti per
 *   pagina): ogni pagina e' una richiesta breve, lontana dal timeout;
 * - ogni pagina viene RITENTATA fino a [MAX_ATTEMPTS] tentativi con attesa
 *   crescente deterministica ([retryDelayMs]: 1 s, 2 s, 4 s, tetto 8 s);
 * - il progresso e' CONSERVATO: le pagine arrivate si persistono subito
 *   (il repository applica pagina per pagina) e il catalogo si costruisce
 *   anche da uno scarico PARZIALE, dichiarato come tale — mai piu'
 *   tutto-o-niente;
 * - ripresa: alla sync successiva si riparte da offset 0 e si completa
 *   senza duplicati (l'applicazione dei pasti e' idempotente per UUID
 *   backend / externalRequestId, stessa semantica di syncMeals);
 * - fine storico = una pagina con meno di [PAGE_SIZE] pasti (o vuota).
 *
 * La sync dei valori giornalieri verso Home NON condivide il problema:
 * viaggia gia' per singole date (richieste piccole, una per giorno) via
 * syncRecent/syncDaily — qui la resilienza si applica allo storico pasti,
 * l'unico scarico monolitico rimasto.
 */
object PagedHistorySyncLogic {
    const val PAGE_SIZE: Int = 10
    const val MAX_ATTEMPTS: Int = 3
    const val BASE_DELAY_MS: Long = 1_000L
    const val MAX_DELAY_MS: Long = 8_000L
    /** Tetto dichiarato di pagine per giro: 200 pagine x 10 = 2.000 pasti. */
    const val MAX_PAGES: Int = 200

    /** Attesa prima del tentativo [attempt] (1 = primo ritentativo): crescente, con tetto. */
    fun retryDelayMs(attempt: Int): Long {
        require(attempt >= 1) { "Tentativo di ritentativo non valido: $attempt" }
        var delay = BASE_DELAY_MS
        repeat(attempt - 1) { delay = minOf(delay * 2, MAX_DELAY_MS) }
        return delay
    }

    /** Offset della pagina [pageIndex] (0-based). */
    fun offsetOf(pageIndex: Int): Int {
        require(pageIndex >= 0) { "Indice pagina negativo: $pageIndex" }
        return pageIndex * PAGE_SIZE
    }

    /** True se una pagina da [fetched] pasti chiude lo storico (pagina corta o vuota). */
    fun isLastPage(fetched: Int): Boolean = fetched < PAGE_SIZE
}

/** Esito dichiarato di un giro di sync storico paginata. */
data class PagedHistoryResult(
    val downloadedMeals: Int,
    val inserted: Int,
    val updated: Int,
    val skipped: Int,
    val pagesCompleted: Int,
    /** True solo se l'ultima pagina (corta/vuota) e' arrivata: storico completo. */
    val complete: Boolean,
    /** Offset della pagina fallita dopo tutti i ritentativi; null se nessuna. */
    val failedOffset: Int?,
    val attemptsOnFailedPage: Int,
) {
    companion object {
        val NOT_CONNECTED: PagedHistoryResult =
            PagedHistoryResult(0, 0, 0, 0, 0, complete = false, failedOffset = null, attemptsOnFailedPage = 0)
    }
}

/** Testi di stato onesti della sync storico paginata (card chat alimenti / Evoluzione). */
object PagedHistoryStatusText {
    fun forChat(result: PagedHistoryResult, mealsOnPhone: Int, catalogSize: Int): String =
        if (result.complete) {
            "Storico backend sincronizzato: $mealsOnPhone pasti sul telefono · $catalogSize alimenti nel database integrato" +
                " (scaricati ${result.downloadedMeals} in ${result.pagesCompleted} pagine;" +
                " nuovi ${result.inserted}, aggiornati ${result.updated}, gia' presenti ${result.skipped})"
        } else {
            "storico: ${result.downloadedMeals} pasti scaricati — PARZIALE" +
                (result.failedOffset?.let { " (pagina a offset $it non riuscita dopo ${result.attemptsOnFailedPage} tentativi)" } ?: "") +
                ": catalogo dai dati sul telefono ($catalogSize alimenti, $mealsOnPhone pasti);" +
                " alla prossima sync si riparte e si completa senza duplicati"
        }

    fun forEvoluzione(result: PagedHistoryResult): String =
        if (result.complete) {
            "Storico pasti dal backend: ${result.downloadedMeals} scaricati in ${result.pagesCompleted} pagine" +
                " (${result.inserted} nuovi, ${result.updated} aggiornati, ${result.skipped} gia' presenti)"
        } else {
            "storico: ${result.downloadedMeals} pasti scaricati — parziale" +
                (result.failedOffset?.let { " (pagina a offset $it non riuscita dopo ${result.attemptsOnFailedPage} tentativi)" } ?: "") +
                "; ripresa alla prossima sync senza duplicati"
        }
}
