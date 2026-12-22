package it.evoluzione.evo4.data.googlehealth

import it.evoluzione.evo4.data.sync.ApplyResult

/**
 * Ponte grezzi -> import Google Health (passo 246, logica pura):
 * dalle righe archiviate in google_health_raw (lette via PostgREST
 * dal trasporto, fuori da qui) all'esito che [GoogleHealthImport] e
 * la persistenza idempotente gia' sanno trattare.
 *
 * Chiude il giro dichiarato ai passi 241-243: il fetcher ARCHIVIA i
 * grezzi, questo ponte li RILEGGE e li rielabora con
 * [GoogleHealthPayloadParsing] + [GoogleHealthMapping] — elaborazione
 * EVO separata e ricalcolabile: ri-eseguire il ponte sugli stessi
 * grezzi produce gli stessi record (la persistenza poi dichiara
 * «gia' aggiornato», nessun duplicato).
 *
 * Onesta':
 * - nessuna riga grezza = esito vuoto DICHIARATO (record zero, tutti
 *   i tipi del piano mancanti): mai una sync «riuscita» senza dati;
 * - tipi senza righe = missingDataTypes in ordine di piano, campi
 *   null mai zero (regola di [GoogleHealthPayloadParsing.assemble]);
 * - duplicati di chiave naturale, righe scartate e tipi solo-archivio
 *   (total-calories) viaggiano nel risultato e nel riepilogo: conteggi
 *   dichiarati, mai assorbiti in silenzio;
 * - date non ISO o finestra vuota = nessun giorno assemblato,
 *   dichiarato da daysAssembled=0 e dal riepilogo, mai date inventate;
 * - questo ponte NON dichiara la fonte «collegata»: quello resta
 *   [GoogleHealthImport.status] (fetcher configurato + consenso);
 *   qui si elabora solo cio' che l'archivio contiene davvero.
 */
data class GoogleHealthRawImportBuild(
    val outcome: GoogleHealthFetchOutcome,
    val daysAssembled: Int,
    /** Righe grezze effettivamente usate (dopo deduplica, solo tipi del piano). */
    val rawRowsUsed: Int,
    val duplicatesDropped: Int,
    val rejectedRows: List<String>,
    /** Tipi archiviati ma fuori dal piano app (es. total-calories): solo archivio. */
    val archiveOnlyTypes: List<String>,
    /**
     * Ultima sincronizzazione REALE dell'archivio (passo 250):
     * fetched_at piu' recente tra le righe deduplicate, o null se
     * nessuna riga lo dichiara. E' un fatto letto dai grezzi, mai
     * l'istante del giro di lettura.
     */
    val latestFetchedAtIso: String? = null,
    /**
     * Righe deduplicate per data_type (passo 251): tutti i tipi
     * presenti in archivio, piano e solo-archivio insieme; base della
     * copertura dichiarata da [GoogleHealthRawCoverage].
     */
    val rowsByDataType: Map<String, Int> = emptyMap(),
    /**
     * Tipi del piano che hanno prodotto un valore in almeno un giorno
     * assemblato (passo 251, dai campi del riepilogo giornaliero):
     * distinto da «righe in archivio» — righe fuori finestra non
     * assemblano nessun giorno e non contano come presenti.
     */
    val presentDataTypes: List<String> = emptyList(),
)

object GoogleHealthRawImport {

    /**
     * Costruisce l'esito import dalle righe grezze per le date date
     * (ordine qualsiasi, duplicati ignorati; date non ISO scartate in
     * silenzio dal filtro ISO di assemble — qui contate come non
     * assemblate). Il mapping risultante e' la fusione dei giorni in
     * ordine crescente, come [GoogleHealthMapping.mapDays].
     */
    fun build(rowsJson: String, dates: List<String>): GoogleHealthRawImportBuild {
        val parsed = GoogleHealthRawStore.parseRows(rowsJson)
        val dedup = GoogleHealthRawStore.dedupe(parsed.rows)
        val pages = GoogleHealthRawStore.pagesByDataType(dedup.rows)
        val validDates = dates.distinct().filter { runCatching {
            GoogleHealthPayloadParsing.assemble(it, emptyMap())
            true
        }.getOrDefault(false) }.sorted()
        val summaries = mutableListOf<GoogleHealthDaySummary>()
        val missing = mutableListOf<String>()
        for (date in validDates) {
            val assembled = GoogleHealthPayloadParsing.assemble(date, pages)
            summaries += assembled.summary
            for (t in assembled.missingDataTypes) if (t !in missing) missing += t
        }
        val mapping = GoogleHealthMapping.mapDays(summaries)
        return GoogleHealthRawImportBuild(
            outcome = GoogleHealthFetchOutcome(mapping, missing),
            daysAssembled = validDates.size,
            rawRowsUsed = dedup.rows.count { it.dataType in GoogleHealthApiPlan.DATA_TYPES },
            duplicatesDropped = dedup.duplicatesDropped,
            rejectedRows = parsed.rejectedRows,
            archiveOnlyTypes = GoogleHealthRawStore.archiveOnlyTypes(dedup.rows),
            latestFetchedAtIso = dedup.rows.mapNotNull { it.fetchedAtIso }.maxOrNull(),
            rowsByDataType = dedup.rows.groupingBy { it.dataType }.eachCount(),
            presentDataTypes = GoogleHealthApiPlan.DATA_TYPES.filter { type ->
                summaries.any { summary ->
                    when (type) {
                        "steps" -> summary.steps != null
                        "distance" -> summary.distanceKm != null
                        "floors" -> summary.floors != null
                        "sleep" -> summary.sleepTotalMin != null
                        "daily-resting-heart-rate" -> summary.restingHrBpm != null
                        "weight" -> summary.weightKg != null
                        "daily-oxygen-saturation" -> summary.spo2AvgPercent != null
                        "daily-heart-rate-variability" -> summary.hrvDailyRmssdMs != null
                        else -> false
                    }
                }
            },
        )
    }

    /** Testo «ultima sincronizzazione archivio» dai grezzi, o null se mai letta. */
    fun lastSyncText(build: GoogleHealthRawImportBuild): String? =
        build.latestFetchedAtIso?.let { "ultima sincronizzazione archivio grezzi: $it" }

    /**
     * Riepilogo onesto del giro sui grezzi. [applied] null = la
     * persistenza non e' stata eseguita: il testo lo dichiara invece
     * di riusare i testi prerequisito di [GoogleHealthImport] (qui il
     * prerequisito mancante sarebbe un altro: i grezzi ci sono, manca
     * la scrittura). Le note archivio (duplicati/righe scartate/tipi
     * solo-archivio) si aggiungono sempre quando presenti.
     */
    fun summarize(
        build: GoogleHealthRawImportBuild,
        applied: ApplyResult?,
        freshnessReferenceIso: String? = null,
    ): String {
        val archiveNotes = buildList {
            if (build.duplicatesDropped > 0) add("${build.duplicatesDropped} righe duplicate di archivio ignorate")
            if (build.rejectedRows.isNotEmpty()) add("${build.rejectedRows.size} righe grezze scartate (dichiarate)")
            if (build.archiveOnlyTypes.isNotEmpty()) {
                add("tipi solo archivio non mappati: ${build.archiveOnlyTypes.joinToString(", ")}")
            }
            val syncNote = lastSyncText(build)
            if (syncNote != null) add(syncNote)
            // Passo 252: freschezza solo con un riferimento dichiarato
            // dal chiamante; senza riferimento resta il solo fatto
            // (ultima sincronizzazione), mai un'eta' inventata.
            if (freshnessReferenceIso != null) {
                add(GoogleHealthRawFreshnessLogic.freshnessText(build, freshnessReferenceIso))
            }
        }
        val coverageNote = if (build.rawRowsUsed > 0 && build.daysAssembled > 0) {
            GoogleHealthRawCoverage.coverageText(build)
        } else {
            null
        }
        // Passo 253: il piano di completamento (passo 252) entra nel
        // riepilogo solo se INCOMPLETO: a copertura piena la nota
        // copertura dice gia' tutto e il piano («nessuna rilettura»)
        // sarebbe un doppione; da incompleto dichiara che cosa una
        // rilettura dovrebbe recuperare, senza spacciarla per fatta.
        val backfillNote = if (build.rawRowsUsed > 0 && build.daysAssembled > 0 &&
            !GoogleHealthRawBackfillPlanner.plan(build).isComplete
        ) {
            GoogleHealthRawBackfillPlanner.planText(build)
        } else {
            null
        }
        val allNotes = archiveNotes + listOfNotNull(coverageNote, backfillNote)
        val suffix = if (allNotes.isEmpty()) "" else " · " + allNotes.joinToString(" · ")
        if (build.rawRowsUsed == 0 && build.daysAssembled > 0) {
            return "Google Health: archivio grezzi vuoto, nessun dato da elaborare$suffix"
        }
        if (applied == null) {
            return "Google Health: ${build.rawRowsUsed} righe grezze elaborate in " +
                "${build.outcome.mapping.records.size} record su ${build.daysAssembled} giorni, " +
                "persistenza non eseguita$suffix"
        }
        return GoogleHealthImport.summarize(
            serverConfigured = true,
            oauthConsentGranted = true,
            mapping = build.outcome.mapping,
            missingDataTypes = build.outcome.missingDataTypes,
            applied = applied,
        ) + suffix
    }
}
