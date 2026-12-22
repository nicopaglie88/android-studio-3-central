package it.evoluzione.evo4.data.googlehealth

/**
 * Serie di presenza PER TIPO grezzi (passo 260, logica pura):
 * per ogni tipo del piano, la sequenza piu' lunga di giorni
 * consecutivi della finestra in cui quel tipo ha prodotto un
 * record elaborato, e la sua serie corrente (che chiude la
 * finestra).
 *
 * Base = copertura per giorno (passo 256). Diverso dalla serie
 * giorni completi (passo 259, tutti i tipi insieme) e dalla
 * priorita' di recupero (passo 258, giorni mancanti): qui la
 * continuita' e' letta tipo per tipo.
 *
 * Onesta':
 * - e' presenza dei record elaborati, non valori ne' prestazioni;
 * - consecutivi = date adiacenti nella finestra dichiarata dal
 *   chiamante; nessuna continuita' fuori finestra dichiarata;
 * - finestra senza date valide = null; tipo mai presente =
 *   serie 0 dichiarata, non omessa.
 */
data class GoogleHealthRawTypeStreak(
    val dataType: String,
    val longestStreak: Int,
    val currentStreak: Int,
    val presentDays: Int,
)

object GoogleHealthRawTypeStreakLogic {

    fun analyze(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): List<GoogleHealthRawTypeStreak>? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.isEmpty()) return null
        return GoogleHealthApiPlan.DATA_TYPES.map { type ->
            var longest = 0
            var run = 0
            var present = 0
            for (entry in entries) {
                if (type in entry.presentTypes) {
                    run++
                    present++
                    if (run > longest) longest = run
                } else {
                    run = 0
                }
            }
            var current = 0
            for (entry in entries.asReversed()) {
                if (type in entry.presentTypes) current++ else break
            }
            GoogleHealthRawTypeStreak(type, longest, current, present)
        }
    }

    fun streakText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val streaks = analyze(build, dates) ?: return null
        // Serie piu' lunga: a parita' vince il primo tipo in ordine di piano.
        val best = streaks.maxByOrNull { it.longestStreak } ?: return null
        val neverPresent = streaks.filter { it.presentDays == 0 }.map { it.dataType }
        return buildString {
            append("serie per tipo grezzi: piu' lunga ${best.dataType} ")
            append("${best.longestStreak} giorni (corrente ${best.currentStreak})")
            if (neverPresent.isNotEmpty()) {
                append("; mai presenti nella finestra: ${neverPresent.joinToString(", ")}")
            }
            append(" (presenza dei record elaborati, non dei valori)")
        }
    }
}
