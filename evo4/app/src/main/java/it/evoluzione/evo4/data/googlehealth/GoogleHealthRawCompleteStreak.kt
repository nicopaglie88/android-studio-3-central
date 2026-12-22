package it.evoluzione.evo4.data.googlehealth

/**
 * Serie di giorni COMPLETI grezzi (passo 259, logica pura):
 * la sequenza piu' lunga di giorni consecutivi della finestra in
 * cui tutti i tipi del piano hanno prodotto un record elaborato,
 * e la serie corrente (giorni completi consecutivi che chiudono
 * la finestra).
 *
 * Base = copertura per giorno (passo 256). Consecutivi = date
 * adiacenti NELLA finestra dichiarata dal chiamante (le date sono
 * gia' la finestra continua del giro): non si inventano date
 * intermedie e non si dichiara continuita' fuori finestra.
 *
 * Onesta':
 * - e' una serie di PRESENZA completa dei record elaborati, non
 *   una serie di buone prestazioni o di sincronizzazioni provate;
 * - finestra senza date valide = null;
 * - nessuna serie (nemmeno 1 giorno completo) = lunghezze 0
 *   dichiarate, non un'assenza di testo.
 */
data class GoogleHealthRawCompleteStreak(
    val totalDays: Int,
    val longestStreak: Int,
    val longestStreakEndDate: String?,
    val currentStreak: Int,
)

object GoogleHealthRawCompleteStreakLogic {

    fun analyze(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): GoogleHealthRawCompleteStreak? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.isEmpty()) return null
        var longest = 0
        var longestEnd: String? = null
        var run = 0
        for (entry in entries) {
            if (entry.isComplete) {
                run++
                // A parita' di lunghezza vince la serie piu' recente:
                // la data di fine dichiarata e' quella dell'ultima
                // serie di lunghezza massima.
                if (run >= longest) {
                    longest = run
                    longestEnd = entry.date
                }
            } else {
                run = 0
            }
        }
        var current = 0
        for (entry in entries.asReversed()) {
            if (entry.isComplete) current++ else break
        }
        return GoogleHealthRawCompleteStreak(
            totalDays = entries.size,
            longestStreak = longest,
            longestStreakEndDate = longestEnd,
            currentStreak = current,
        )
    }

    fun streakText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val streak = analyze(build, dates) ?: return null
        val longestText = if (streak.longestStreak == 0) {
            "serie piu' lunga 0 giorni (nessun giorno completo nella finestra)"
        } else {
            "serie piu' lunga ${streak.longestStreak} giorni (fino al ${streak.longestStreakEndDate})"
        }
        return "giorni completi grezzi: $longestText; " +
            "serie corrente ${streak.currentStreak} giorni su ${streak.totalDays} " +
            "(completezza di presenza dei record elaborati, non dei valori)"
    }
}
