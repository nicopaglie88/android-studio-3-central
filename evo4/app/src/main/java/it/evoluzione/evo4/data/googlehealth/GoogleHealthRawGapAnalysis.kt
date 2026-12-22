package it.evoluzione.evo4.data.googlehealth

/**
 * Analisi dei VUOTI nella finestra grezzi (passo 257, logica pura):
 * sequenze consecutive di giorni senza alcun record elaborato e di
 * giorni parziali, piu' la sequenza vuota in coda alla finestra.
 *
 * Base = copertura per giorno (passo 256). Serve a distinguere un
 * buco isolato da un'assenza prolungata quando si decide se una
 * rilettura estesa ha senso.
 *
 * Onesta':
 * - un vuoto e' un ESITO dell'elaborazione sulla finestra
 *   dichiarata (nessun record elaborato), mai «dati persi»: puo'
 *   essere assenza di attivita' o di sincronizzazione del device;
 * - le sequenze sono calcolate solo sulle date dichiarate dal
 *   chiamante, in ordine: nessuna data fuori finestra e' inventata;
 * - finestra vuota o senza date valide = nessun testo (null).
 */
data class GoogleHealthRawGapAnalysis(
    val totalDays: Int,
    val longestEmptyStreak: Int,
    val longestPartialStreak: Int,
    val trailingEmptyStreak: Int,
)

object GoogleHealthRawGapAnalysisLogic {

    fun analyze(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): GoogleHealthRawGapAnalysis? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.isEmpty()) return null
        var longestEmpty = 0
        var longestPartial = 0
        var runEmpty = 0
        var runPartial = 0
        for (entry in entries) {
            runEmpty = if (entry.isEmpty) runEmpty + 1 else 0
            runPartial = if (!entry.isEmpty && !entry.isComplete) runPartial + 1 else 0
            if (runEmpty > longestEmpty) longestEmpty = runEmpty
            if (runPartial > longestPartial) longestPartial = runPartial
        }
        var trailing = 0
        for (entry in entries.asReversed()) {
            if (entry.isEmpty) trailing++ else break
        }
        return GoogleHealthRawGapAnalysis(
            totalDays = entries.size,
            longestEmptyStreak = longestEmpty,
            longestPartialStreak = longestPartial,
            trailingEmptyStreak = trailing,
        )
    }

    fun gapText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val analysis = analyze(build, dates) ?: return null
        return "analisi vuoti: sequenza piu' lunga senza record elaborati " +
            "${analysis.longestEmptyStreak} giorni su ${analysis.totalDays} " +
            "(esito dell'elaborazione, non dati persi dichiarati); " +
            "sequenza parziale piu' lunga ${analysis.longestPartialStreak} giorni; " +
            "giorni finali consecutivi senza record: ${analysis.trailingEmptyStreak}"
    }
}
