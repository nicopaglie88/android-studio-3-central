package it.evoluzione.evo4.data.googlehealth

/**
 * Co-presenza tra tipi grezzi (passo 264, logica pura): per ogni
 * coppia di tipi del piano, in quanti giorni della finestra sono
 * presenti ENTRAMBI con record elaborati; coppia piu' frequente
 * (a parita' vince la prima in ordine di piano) e tipi presenti
 * ma mai insieme a un altro tipo (isolati).
 *
 * Base = copertura per giorno (passo 256). Diverso dalla
 * distribuzione per conteggio (passo 263): qui conta QUALI tipi
 * compaiono insieme, non solo quanti.
 *
 * Onesta':
 * - co-presenza dei record elaborati, mai correlazione tra i
 *   valori ne' relazione causale tra le misure;
 * - tipo mai presente non e' «isolato»: e' assente, dichiarato
 *   a parte da copertura/dettaglio;
 * - finestra senza date valide = null.
 */
data class GoogleHealthRawTypePairOverlap(
    val topPair: Pair<String, String>?,
    val topPairDays: Int,
    val isolatedTypes: List<String>,
    val daysWithMultipleTypes: Int,
    val totalDays: Int,
)

object GoogleHealthRawTypePairOverlapLogic {

    fun analyze(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): GoogleHealthRawTypePairOverlap? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.isEmpty()) return null
        val plan = GoogleHealthApiPlan.DATA_TYPES
        var topPair: Pair<String, String>? = null
        var topDays = 0
        for (i in plan.indices) {
            for (j in i + 1 until plan.size) {
                val days = entries.count { plan[i] in it.presentTypes && plan[j] in it.presentTypes }
                if (days > topDays) {
                    topDays = days
                    topPair = plan[i] to plan[j]
                }
            }
        }
        val isolated = plan.filter { type ->
            entries.any { type in it.presentTypes } &&
                entries.none { type in it.presentTypes && it.presentTypes.size > 1 }
        }
        return GoogleHealthRawTypePairOverlap(
            topPair = topPair,
            topPairDays = topDays,
            isolatedTypes = isolated,
            daysWithMultipleTypes = entries.count { it.presentTypes.size > 1 },
            totalDays = entries.size,
        )
    }

    fun overlapText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val o = analyze(build, dates) ?: return null
        return buildString {
            append("co-presenza tipi grezzi:")
            if (o.topPair != null) {
                append(" coppia piu' frequente ${o.topPair.first}+${o.topPair.second} in ${o.topPairDays} giorni")
            } else {
                append(" nessuna coppia mai presente insieme")
            }
            append("; giorni con piu' tipi ${o.daysWithMultipleTypes}/${o.totalDays}")
            append("; tipi presenti ma sempre da soli ${o.isolatedTypes.size}")
            if (o.isolatedTypes.isNotEmpty()) append(" (${o.isolatedTypes.joinToString(", ")})")
            append(" (co-presenza dei record elaborati, non correlazione tra valori ne' relazione causale)")
        }
    }
}
