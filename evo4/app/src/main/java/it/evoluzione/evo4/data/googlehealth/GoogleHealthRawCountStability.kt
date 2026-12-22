package it.evoluzione.evo4.data.googlehealth

/**
 * Stabilita' del conteggio tipi della copertura grezzi
 * (passo 267, logica pura): serie piu' lunga di giorni
 * consecutivi della finestra con lo STESSO numero di tipi
 * presenti (a parita' di lunghezza vince la serie piu'
 * recente, con conteggio e data di fine dichiarati) e serie
 * corrente che chiude la finestra.
 *
 * Base = copertura per giorno (passo 256). Diverso dalla
 * variazione giorno-giorno (passo 264, transizioni e salti):
 * qui conta la durata delle sequenze a conteggio costante.
 *
 * Onesta':
 * - stabilita' del CONTEGGIO dei tipi presenti nei record
 *   elaborati, mai dei valori ne' della composizione: due
 *   giorni con lo stesso conteggio possono avere tipi diversi;
 * - finestra senza date valide = null; un solo giorno = serie
 *   lunga e corrente 1 dichiarate.
 */
data class GoogleHealthRawCountStability(
    val longestRun: Int,
    val longestRunCount: Int,
    val longestRunEndDate: String?,
    val currentRun: Int,
    val currentRunCount: Int,
    val totalDays: Int,
)

object GoogleHealthRawCountStabilityLogic {

    fun analyze(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): GoogleHealthRawCountStability? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.isEmpty()) return null
        var longestRun = 1
        var longestCount = entries.first().presentTypes.size
        var longestEnd: String? = entries.first().date
        var run = 1
        for (i in 1 until entries.size) {
            run = if (entries[i].presentTypes.size == entries[i - 1].presentTypes.size) run + 1 else 1
            if (run >= longestRun) {
                longestRun = run
                longestCount = entries[i].presentTypes.size
                longestEnd = entries[i].date
            }
        }
        var currentRun = 1
        for (i in entries.size - 2 downTo 0) {
            if (entries[i].presentTypes.size == entries.last().presentTypes.size) currentRun++ else break
        }
        return GoogleHealthRawCountStability(
            longestRun = longestRun,
            longestRunCount = longestCount,
            longestRunEndDate = longestEnd,
            currentRun = currentRun,
            currentRunCount = entries.last().presentTypes.size,
            totalDays = entries.size,
        )
    }

    fun stabilityText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val s = analyze(build, dates) ?: return null
        val total = GoogleHealthApiPlan.DATA_TYPES.size
        return buildString {
            append("stabilita' conteggio copertura grezzi:")
            append(" serie piu' lunga a conteggio costante ${s.longestRun} giorni a ${s.longestRunCount}/$total tipi (fino al ${s.longestRunEndDate})")
            append("; serie corrente ${s.currentRun} giorni a ${s.currentRunCount}/$total tipi")
            append(" (stabilita' del numero di tipi presenti nei record elaborati, non dei valori ne' della composizione)")
        }
    }
}
