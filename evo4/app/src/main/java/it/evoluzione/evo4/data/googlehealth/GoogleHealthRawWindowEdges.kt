package it.evoluzione.evo4.data.googlehealth

/**
 * Bordi della finestra grezzi (passo 263, logica pura): quali
 * tipi del piano sono presenti con record elaborati il PRIMO
 * giorno della finestra e quali l'ULTIMO, e la loro relazione
 * (entrambi i bordi / solo inizio / solo fine / nessun bordo).
 *
 * Base = copertura per giorno (passo 256). Complementare a
 * prima comparsa (passo 262) e recenza (passo 260): qui conta
 * solo la presenza ai due estremi della finestra.
 *
 * Onesta':
 * - i bordi sono i confini della FINESTRA di rilettura, non
 *   l'inizio o la fine della fonte ne' del suo collegamento;
 * - assenza a un bordo = nessun record elaborato quel giorno,
 *   non dati persi ne' fonte disconnessa;
 * - finestra con meno di 2 date valide = null (bordi coincidenti
 *   non confrontabili).
 */
data class GoogleHealthRawWindowEdges(
    val firstDate: String,
    val lastDate: String,
    val atBothEdges: List<String>,
    val onlyAtStart: List<String>,
    val onlyAtEnd: List<String>,
    val atNoEdge: List<String>,
)

object GoogleHealthRawWindowEdgesLogic {

    fun analyze(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): GoogleHealthRawWindowEdges? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.size < 2) return null
        val first = entries.first().presentTypes.toSet()
        val last = entries.last().presentTypes.toSet()
        val plan = GoogleHealthApiPlan.DATA_TYPES
        return GoogleHealthRawWindowEdges(
            firstDate = entries.first().date,
            lastDate = entries.last().date,
            atBothEdges = plan.filter { it in first && it in last },
            onlyAtStart = plan.filter { it in first && it !in last },
            onlyAtEnd = plan.filter { it !in first && it in last },
            atNoEdge = plan.filter { it !in first && it !in last },
        )
    }

    fun edgesText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val e = analyze(build, dates) ?: return null
        return buildString {
            append("bordi finestra grezzi (${e.firstDate} / ${e.lastDate}):")
            append(" a entrambi i bordi ${e.atBothEdges.size}")
            if (e.atBothEdges.isNotEmpty()) append(" (${e.atBothEdges.joinToString(", ")})")
            append("; solo all'inizio ${e.onlyAtStart.size}")
            if (e.onlyAtStart.isNotEmpty()) append(" (${e.onlyAtStart.joinToString(", ")})")
            append("; solo alla fine ${e.onlyAtEnd.size}")
            if (e.onlyAtEnd.isNotEmpty()) append(" (${e.onlyAtEnd.joinToString(", ")})")
            append("; a nessun bordo ${e.atNoEdge.size}")
            if (e.atNoEdge.isNotEmpty()) append(" (${e.atNoEdge.joinToString(", ")})")
            append(" (bordi della finestra di rilettura, non inizio/fine della fonte ne' collegamento)")
        }
    }
}
