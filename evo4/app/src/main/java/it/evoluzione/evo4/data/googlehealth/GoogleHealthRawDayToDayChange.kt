package it.evoluzione.evo4.data.googlehealth

/**
 * Variazione giorno-giorno della copertura grezzi (passo 264,
 * logica pura): sequenza del numero di tipi presenti per giorno;
 * quante coppie di giorni consecutivi cambiano conteggio
 * (transizioni) e quante restano stabili, salto assoluto massimo
 * tra giorni consecutivi (con data e direzione) e variazione
 * netta primo->ultimo giorno.
 *
 * Base = copertura per giorno (passo 256). Diverso dal trend di
 * presenza (passo 258, meta' contro meta'): qui conta la
 * variabilita' locale tra giorni adiacenti.
 *
 * Onesta':
 * - variazione della PRESENZA dei record elaborati, mai dei
 *   valori ne' della qualita' delle misure;
 * - un salto puo' dipendere dalla finestra/sincronizzazione:
 *   nessun giudizio sulla fonte viene dichiarato;
 * - finestra con meno di 2 date valide = null.
 */
data class GoogleHealthRawDayToDayChange(
    val transitions: Int,
    val stablePairs: Int,
    val maxJump: Int,
    val maxJumpDate: String?,
    val netChange: Int,
    val totalDays: Int,
)

object GoogleHealthRawDayToDayChangeLogic {

    fun analyze(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): GoogleHealthRawDayToDayChange? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.size < 2) return null
        val counts = entries.map { it.presentTypes.size }
        var transitions = 0
        var maxJump = 0
        var maxJumpDate: String? = null
        for (i in 1 until counts.size) {
            val delta = counts[i] - counts[i - 1]
            if (delta != 0) transitions++
            if (kotlin.math.abs(delta) > maxJump) {
                maxJump = kotlin.math.abs(delta)
                maxJumpDate = entries[i].date
            }
        }
        return GoogleHealthRawDayToDayChange(
            transitions = transitions,
            stablePairs = (counts.size - 1) - transitions,
            maxJump = maxJump,
            maxJumpDate = maxJumpDate,
            netChange = counts.last() - counts.first(),
            totalDays = entries.size,
        )
    }

    fun changeText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val c = analyze(build, dates) ?: return null
        val total = GoogleHealthApiPlan.DATA_TYPES.size
        return buildString {
            append("variazione giorno-giorno copertura grezzi: transizioni ${c.transitions}, coppie stabili ${c.stablePairs}")
            append("; salto massimo ${c.maxJump} tipi")
            if (c.maxJumpDate != null) append(" il ${c.maxJumpDate}")
            append("; variazione netta primo-ultimo ${if (c.netChange > 0) "+" else ""}${c.netChange} su scala 0-$total")
            append(" (variazione della presenza dei record elaborati, non dei valori ne' giudizio sulla fonte)")
        }
    }
}
