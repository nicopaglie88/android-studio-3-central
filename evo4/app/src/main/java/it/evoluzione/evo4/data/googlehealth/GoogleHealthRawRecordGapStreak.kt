package it.evoluzione.evo4.data.googlehealth

/**
 * Serie di giorni SENZA record elaborati grezzi (passo 278,
 * logica pura): sulla finestra dichiarata, serie piu'
 * lunga di giorni consecutivi senza alcun record elaborato
 * (parita' di lunghezza -> la piu' recente, con data di
 * fine dichiarata) e serie corrente che chiude la finestra;
 * giorni con e senza record conteggiati.
 *
 * Base = record del mapping del build + date della finestra
 * dichiarate dal chiamante. Complementare alla serie giorni
 * con record (passo 276): qui la serie e' di giorni VUOTI.
 * Diverso dall'analisi vuoti (passo 257, basata sui tipi
 * presenti): qui conta l'assenza di RECORD elaborati.
 *
 * Onesta':
 * - assenza dei record elaborati nella finestra dichiarata,
 *   mai dati persi ne' giudizio sulla fonte: un giorno senza
 *   record e' un esito dell'elaborazione in finestra;
 * - record fuori finestra esclusi;
 * - nessuna data valida = null; finestra tutta con record =
 *   serie 0 dichiarate, non null.
 */
data class GoogleHealthRawRecordGapStreak(
    val longestGap: Int,
    val longestEndDate: String?,
    val currentGap: Int,
    val daysWithRecords: Int,
    val daysWithoutRecords: Int,
)

object GoogleHealthRawRecordGapStreakLogic {

    fun analyze(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): GoogleHealthRawRecordGapStreak? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.isEmpty()) return null
        val windowDates = entries.map { it.date }.toSet()
        val datesWithRecords: Set<String> =
            build.outcome.mapping.records
                .filter { it.recordDate in windowDates }
                .map { it.recordDate }
                .toSet()
        var longest = 0
        var longestEnd: String? = null
        var run = 0
        var withRecords = 0
        for (entry in entries) {
            if (entry.date in datesWithRecords) {
                withRecords += 1
                run = 0
            } else {
                run += 1
                // Parita' di lunghezza: vince la serie piu' recente.
                if (run >= longest) {
                    longest = run
                    longestEnd = entry.date
                }
            }
        }
        var current = 0
        for (entry in entries.asReversed()) {
            if (entry.date in datesWithRecords) break else current += 1
        }
        return GoogleHealthRawRecordGapStreak(
            longestGap = longest,
            longestEndDate = longestEnd,
            currentGap = current,
            daysWithRecords = withRecords,
            daysWithoutRecords = entries.size - withRecords,
        )
    }

    fun recordGapText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val s = analyze(build, dates) ?: return null
        return buildString {
            append("serie giorni senza record grezzi:")
            if (s.longestGap > 0) {
                append(" piu' lunga ${s.longestGap} giorni (fino al ${s.longestEndDate}, parita' -> piu' recente);")
            } else {
                append(" nessun giorno senza record;")
            }
            append(" corrente ${s.currentGap};")
            append(" giorni con record ${s.daysWithRecords}, senza ${s.daysWithoutRecords}")
            append(" (assenza dei record elaborati nella finestra dichiarata, non dati persi ne' giudizio sulla fonte)")
        }
    }
}
