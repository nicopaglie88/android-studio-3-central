package it.evoluzione.evo4.data.googlehealth

/**
 * Riepilogo compatto del giro grezzi (passo 256, logica pura):
 * UNA riga che riassume copertura, salute archivio, righe lette e
 * ultima sincronizzazione reale, per una lettura rapida in
 * Evoluzione senza perdere i dettagli (che restano nei testi
 * completi dei passi 251/252/255).
 *
 * Onesta':
 * - ogni campo viene da logiche gia' dichiarate (copertura passo
 *   251, salute passo 255, ultima sync passo 250): nessun fatto
 *   nuovo e nessuna fonte dichiarata «collegata» da questo giro;
 * - ultima sincronizzazione assente = «non dichiarata dai grezzi»,
 *   mai sostituita dall'istante del giro;
 * - archivio vuoto = riga dedicata, distinta da copertura parziale.
 */
object GoogleHealthRawSummaryDigestLogic {

    fun digestText(
        build: GoogleHealthRawImportBuild,
        referenceIso: String?,
    ): String {
        if (build.rawRowsUsed == 0 && build.rowsByDataType.values.all { it == 0 }) {
            return "riassunto grezzi: archivio vuoto in questo giro; " +
                "ultima sincronizzazione non dichiarata dai grezzi"
        }
        val present = GoogleHealthRawCoverage.presentCount(build)
        val total = GoogleHealthApiPlan.DATA_TYPES.size
        val health = GoogleHealthRawArchiveHealthLogic.status(build, referenceIso)
        val healthLabel = when (health) {
            GoogleHealthRawArchiveHealthStatus.EMPTY -> "vuoto"
            GoogleHealthRawArchiveHealthStatus.PARTIAL -> "parziale"
            GoogleHealthRawArchiveHealthStatus.COMPLETE_FRESH -> "completo e fresco"
            GoogleHealthRawArchiveHealthStatus.COMPLETE_STALE -> "completo ma non recente"
            GoogleHealthRawArchiveHealthStatus.COMPLETE_VERY_STALE -> "completo ma molto datato"
            GoogleHealthRawArchiveHealthStatus.COMPLETE_FRESHNESS_UNKNOWN -> "completo, freschezza non determinabile"
            GoogleHealthRawArchiveHealthStatus.COMPLETE_FUTURE_DECLARED -> "completo, sincronizzazione futura dichiarata"
        }
        val sync = build.latestFetchedAtIso ?: "non dichiarata dai grezzi"
        return "riassunto grezzi: copertura $present/$total tipi · salute $healthLabel · " +
            "${build.rawRowsUsed} righe deduplicate su ${build.daysAssembled} giorni · " +
            "ultima sincronizzazione: $sync"
    }
}
