package it.evoluzione.evo4.data.googlehealth

/**
 * Prima comparsa PER TIPO grezzi (passo 262, logica pura): per
 * ogni tipo del piano, la prima data della finestra con un
 * record elaborato di quel tipo e i giorni dall'inizio finestra
 * alla prima comparsa (0 = presente dal primo giorno).
 *
 * Base = copertura per giorno (passo 256). Complementare alla
 * recenza per tipo (passo 260, ultima comparsa): qui si legge
 * l'INIZIO della presenza nella finestra.
 *
 * Onesta':
 * - e' prima comparsa dei record elaborati NELLA finestra, non
 *   prima misura in assoluto ne' data di collegamento della fonte;
 * - tipo mai presente = data null e giorni null, dichiarati mai
 *   comparso nella finestra, mai una data stimata;
 * - finestra senza date valide = null.
 */
data class GoogleHealthRawTypeFirstSeen(
    val dataType: String,
    val firstDate: String?,
    val daysFromWindowStart: Int?,
)

object GoogleHealthRawTypeFirstSeenLogic {

    fun analyze(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): List<GoogleHealthRawTypeFirstSeen>? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.isEmpty()) return null
        return GoogleHealthApiPlan.DATA_TYPES.map { type ->
            val idx = entries.indexOfFirst { type in it.presentTypes }
            if (idx < 0) GoogleHealthRawTypeFirstSeen(type, null, null)
            else GoogleHealthRawTypeFirstSeen(type, entries[idx].date, idx)
        }
    }

    fun firstSeenText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val seen = analyze(build, dates) ?: return null
        // Comparsa piu' tardiva: a parita' vince il primo tipo in ordine di piano.
        val latest = seen.filter { it.daysFromWindowStart != null }
            .maxByOrNull { it.daysFromWindowStart!! }
        val never = seen.filter { it.firstDate == null }.map { it.dataType }
        val fromStart = seen.filter { it.daysFromWindowStart == 0 }.map { it.dataType }
        return buildString {
            append("prima comparsa per tipo grezzi:")
            if (latest != null) {
                append(" piu' tardiva ${latest.dataType} il ${latest.firstDate} " +
                    "(dopo ${latest.daysFromWindowStart} giorni dall'inizio finestra)")
            } else {
                append(" nessun tipo presente nella finestra")
            }
            if (fromStart.isNotEmpty()) {
                append("; presenti dal primo giorno: ${fromStart.joinToString(", ")}")
            }
            if (never.isNotEmpty()) {
                append("; mai comparsi nella finestra: ${never.joinToString(", ")}")
            }
            append(" (prima comparsa dei record elaborati nella finestra, non prima misura in assoluto ne' collegamento della fonte)")
        }
    }
}
