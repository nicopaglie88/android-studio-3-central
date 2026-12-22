package it.evoluzione.evo4.data.googlehealth

/**
 * Giorni in esclusiva per tipo grezzi (passo 273, logica
 * pura): giorni della finestra in cui UN SOLO tipo del piano
 * e' presente (giorni «in esclusiva»), conteggiati per tipo;
 * tipo con piu' giorni in esclusiva (parita' -> ordine di
 * piano); giorni con piu' tipi e giorni vuoti dichiarati
 * a parte.
 *
 * Base = copertura per giorno (passo 256). Diverso dalla
 * co-presenza tra tipi (passo 264, coppie) e dai tipi isolati
 * di quel passo (presenti ma mai in coppia): qui si contano
 * i GIORNI in cui il tipo e' l'unico presente.
 *
 * Onesta':
 * - esclusiva della presenza dei record elaborati in quel
 *   giorno, mai un giudizio sul giorno ne' sulla fonte;
 * - nessun giorno in esclusiva = tipo top null dichiarato;
 * - nessuna data valida = null.
 */
data class GoogleHealthRawSoloDays(
    val soloDaysByType: Map<String, Int>,
    val topSoloType: String?,
    val topSoloDays: Int,
    val totalSoloDays: Int,
    val multiTypeDays: Int,
    val emptyDays: Int,
)

object GoogleHealthRawSoloDaysLogic {

    fun analyze(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): GoogleHealthRawSoloDays? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.isEmpty()) return null
        val counts = linkedMapOf<String, Int>()
        for (type in GoogleHealthApiPlan.DATA_TYPES) counts[type] = 0
        var solo = 0
        var multi = 0
        var empty = 0
        for (entry in entries) {
            when {
                entry.isEmpty -> empty++
                entry.presentTypes.size == 1 -> {
                    solo++
                    val type = entry.presentTypes.first()
                    counts[type] = (counts[type] ?: 0) + 1
                }
                else -> multi++
            }
        }
        var top: String? = null
        var topCount = 0
        for (type in GoogleHealthApiPlan.DATA_TYPES) {
            val count = counts[type] ?: 0
            if (count > topCount) {
                topCount = count
                top = type
            }
        }
        return GoogleHealthRawSoloDays(
            soloDaysByType = counts,
            topSoloType = top,
            topSoloDays = topCount,
            totalSoloDays = solo,
            multiTypeDays = multi,
            emptyDays = empty,
        )
    }

    fun soloDaysText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val s = analyze(build, dates) ?: return null
        return buildString {
            append("giorni in esclusiva grezzi: ${s.totalSoloDays} giorni con un solo tipo")
            if (s.topSoloType != null) {
                append(", piu' esclusivo ${s.topSoloType} (${s.topSoloDays} giorni)")
            } else {
                append(", nessun tipo mai da solo")
            }
            append("; giorni con piu' tipi ${s.multiTypeDays}, giorni vuoti ${s.emptyDays}")
            append(" (esclusiva della presenza dei record elaborati nel giorno, non giudizio sul giorno ne' sulla fonte)")
        }
    }
}
