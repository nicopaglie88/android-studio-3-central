package it.evoluzione.evo4.data.googlehealth

/**
 * Stagnazione della copertura CUMULATIVA grezzi (passo 262,
 * logica pura): sequenza piu' lunga di giorni consecutivi della
 * finestra in cui la copertura cumulativa NON cresce (nessun
 * tipo nuovo rispetto ai giorni precedenti) e stagnazione
 * corrente che chiude la finestra.
 *
 * Base = copertura cumulativa (passo 261). Diverso dai vuoti
 * per tipo (passo 261: assenza di un tipo) e dall'analisi vuoti
 * globale (passo 257): qui si misura la pausa di CRESCITA della
 * copertura, anche in giorni con record di tipi gia' visti.
 *
 * Onesta':
 * - il primo giorno non conta come stagnazione: non c'e' un
 *   livello precedente con cui confrontarlo;
 * - stagnazione = nessun tipo NUOVO elaborato, non assenza di
 *   dati ne' fonte ferma: i tipi gia' visti possono esserci;
 * - copertura completa raggiunta: la stagnazione dopo quel
 *   punto e' attesa e il testo lo dichiara;
 * - finestra con meno di 2 date valide = null.
 */
data class GoogleHealthRawCumulativeStagnation(
    val longestStagnation: Int,
    val currentStagnation: Int,
    val fullCoverageDate: String?,
)

object GoogleHealthRawCumulativeStagnationLogic {

    fun analyze(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): GoogleHealthRawCumulativeStagnation? {
        val series = GoogleHealthRawCumulativeCoverageLogic.analyze(build, dates) ?: return null
        if (series.size < 2) return null
        var longest = 0
        var run = 0
        for (i in 1 until series.size) {
            if (series[i].newTypesThatDay.isEmpty()) {
                run++
                if (run > longest) longest = run
            } else {
                run = 0
            }
        }
        var current = 0
        for (i in series.size - 1 downTo 1) {
            if (series[i].newTypesThatDay.isEmpty()) current++ else break
        }
        val fullDate = GoogleHealthRawCumulativeCoverageLogic.firstFullCoverageDate(build, dates)
        return GoogleHealthRawCumulativeStagnation(longest, current, fullDate)
    }

    fun stagnationText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val s = analyze(build, dates) ?: return null
        return buildString {
            append("stagnazione copertura cumulativa grezzi: piu' lunga ${s.longestStagnation} giorni, " +
                "corrente ${s.currentStagnation} giorni")
            if (s.fullCoverageDate != null) {
                append("; copertura completa raggiunta il ${s.fullCoverageDate}: " +
                    "la stagnazione successiva e' attesa, non un'anomalia")
            }
            append(" (nessun tipo nuovo elaborato, non assenza di dati ne' fonte ferma)")
        }
    }
}
