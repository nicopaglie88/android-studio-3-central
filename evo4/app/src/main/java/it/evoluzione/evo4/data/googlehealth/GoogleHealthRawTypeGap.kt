package it.evoluzione.evo4.data.googlehealth

/**
 * Vuoti di presenza PER TIPO grezzi (passo 261, logica pura):
 * per ogni tipo del piano, la sequenza piu' lunga di giorni
 * consecutivi della finestra SENZA un record elaborato di quel
 * tipo, e il vuoto corrente (che chiude la finestra).
 *
 * Base = copertura per giorno (passo 256). Diverso dall'analisi
 * vuoti globale (passo 257, giorni senza record di NESSUN tipo o
 * parziali) e dalla serie di presenza per tipo (passo 260): qui
 * l'assenza e' letta tipo per tipo.
 *
 * Onesta':
 * - e' assenza dei record elaborati nella finestra dichiarata,
 *   non dati persi ne' fonte scollegata: un tipo puo' mancare
 *   perche' quel giorno non e' stato misurato/sincronizzato;
 * - tipo mai presente = vuoto lungo tutta la finestra, dichiarato;
 * - tipo sempre presente = vuoto 0 dichiarato, non omesso;
 * - finestra senza date valide = null.
 */
data class GoogleHealthRawTypeGap(
    val dataType: String,
    val longestGap: Int,
    val currentGap: Int,
    val absentDays: Int,
)

object GoogleHealthRawTypeGapLogic {

    fun analyze(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): List<GoogleHealthRawTypeGap>? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.isEmpty()) return null
        return GoogleHealthApiPlan.DATA_TYPES.map { type ->
            var longest = 0
            var run = 0
            var absent = 0
            for (entry in entries) {
                if (type in entry.presentTypes) {
                    run = 0
                } else {
                    run++
                    absent++
                    if (run > longest) longest = run
                }
            }
            var current = 0
            for (entry in entries.asReversed()) {
                if (type in entry.presentTypes) break else current++
            }
            GoogleHealthRawTypeGap(type, longest, current, absent)
        }
    }

    fun gapText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val gaps = analyze(build, dates) ?: return null
        // Vuoto piu' lungo: a parita' vince il primo tipo in ordine di piano.
        val worst = gaps.maxByOrNull { it.longestGap } ?: return null
        val alwaysPresent = gaps.filter { it.longestGap == 0 }.map { it.dataType }
        return buildString {
            append("vuoti per tipo grezzi: piu' lungo ${worst.dataType} ")
            append("${worst.longestGap} giorni (corrente ${worst.currentGap})")
            if (alwaysPresent.isNotEmpty()) {
                append("; sempre presenti: ${alwaysPresent.joinToString(", ")}")
            }
            append(" (assenza dei record elaborati nella finestra, non dati persi ne' fonte scollegata)")
        }
    }
}
