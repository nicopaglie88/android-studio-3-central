package it.evoluzione.evo4.data.googlehealth

/**
 * Salute complessiva dell'archivio grezzi (passo 255, logica pura):
 * combina copertura per tipo (passo 251) e freschezza (passo 252)
 * in UN verdetto dichiarato per il riepilogo Evoluzione.
 *
 * Onesta':
 * - il verdetto parla SOLO dell'archivio letto in questo giro:
 *   mai dichiara la fonte «collegata» (resta GoogleHealthImport.status,
 *   fetcher + consenso) e mai promette che il fetcher stia girando;
 * - archivio vuoto = EMPTY, distinto da copertura parziale;
 * - copertura completa con freschezza non determinabile =
 *   COMPLETE_FRESHNESS_UNKNOWN, mai «fresco» per cortesia;
 * - freschezza futura dichiarata (orologi non allineati) resta
 *   visibile nel verdetto, mai assorbita come fresca.
 */
enum class GoogleHealthRawArchiveHealthStatus {
    EMPTY,
    PARTIAL,
    COMPLETE_FRESH,
    COMPLETE_STALE,
    COMPLETE_VERY_STALE,
    COMPLETE_FRESHNESS_UNKNOWN,
    COMPLETE_FUTURE_DECLARED,
}

object GoogleHealthRawArchiveHealthLogic {

    fun status(
        build: GoogleHealthRawImportBuild,
        referenceIso: String?,
    ): GoogleHealthRawArchiveHealthStatus {
        if (build.rawRowsUsed == 0 && build.rowsByDataType.values.all { it == 0 }) {
            return GoogleHealthRawArchiveHealthStatus.EMPTY
        }
        if (!GoogleHealthRawCoverage.isComplete(build)) {
            return GoogleHealthRawArchiveHealthStatus.PARTIAL
        }
        return when (GoogleHealthRawFreshnessLogic.evaluate(build, referenceIso).status) {
            GoogleHealthRawFreshnessStatus.FRESH -> GoogleHealthRawArchiveHealthStatus.COMPLETE_FRESH
            GoogleHealthRawFreshnessStatus.STALE -> GoogleHealthRawArchiveHealthStatus.COMPLETE_STALE
            GoogleHealthRawFreshnessStatus.VERY_STALE -> GoogleHealthRawArchiveHealthStatus.COMPLETE_VERY_STALE
            GoogleHealthRawFreshnessStatus.FUTURE_DECLARED -> GoogleHealthRawArchiveHealthStatus.COMPLETE_FUTURE_DECLARED
            GoogleHealthRawFreshnessStatus.UNKNOWN -> GoogleHealthRawArchiveHealthStatus.COMPLETE_FRESHNESS_UNKNOWN
        }
    }

    /** Testo di salute per il riepilogo Evoluzione. */
    fun healthText(
        build: GoogleHealthRawImportBuild,
        referenceIso: String?,
    ): String {
        val present = GoogleHealthRawCoverage.presentCount(build)
        val total = GoogleHealthApiPlan.DATA_TYPES.size
        return when (status(build, referenceIso)) {
            GoogleHealthRawArchiveHealthStatus.EMPTY ->
                "salute archivio grezzi: vuoto (nessuna riga letta in questo giro)"
            GoogleHealthRawArchiveHealthStatus.PARTIAL ->
                "salute archivio grezzi: parziale (copertura $present/$total tipi presenti; la fonte resta dichiarata da fetcher e consenso, non da questo giro)"
            GoogleHealthRawArchiveHealthStatus.COMPLETE_FRESH ->
                "salute archivio grezzi: completo e fresco (copertura $present/$total)"
            GoogleHealthRawArchiveHealthStatus.COMPLETE_STALE ->
                "salute archivio grezzi: completo ma non recente (copertura $present/$total)"
            GoogleHealthRawArchiveHealthStatus.COMPLETE_VERY_STALE ->
                "salute archivio grezzi: completo ma molto datato (copertura $present/$total)"
            GoogleHealthRawArchiveHealthStatus.COMPLETE_FRESHNESS_UNKNOWN ->
                "salute archivio grezzi: completo, freschezza non determinabile (copertura $present/$total)"
            GoogleHealthRawArchiveHealthStatus.COMPLETE_FUTURE_DECLARED ->
                "salute archivio grezzi: completo, ultima sincronizzazione successiva al riferimento (orologi non allineati, dichiarato)"
        }
    }
}
