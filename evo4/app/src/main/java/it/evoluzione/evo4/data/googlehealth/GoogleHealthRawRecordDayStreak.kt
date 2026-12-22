package it.evoluzione.evo4.data.googlehealth

/**
 * Serie di giorni con record elaborati grezzi (passo 276,
 * logica pura): sulla finestra dichiarata, serie piu'
 * lunga di giorni consecutivi con almeno un record
 * elaborato (parita' di lunghezza -> la piu' recente, con
 * data di fine dichiarata) e serie corrente che chiude la
 * finestra; giorni con e senza record conteggiati.
 *
 * Base = record del mapping del build + date della finestra
 * dichiarate dal chiamante. Complementare all'analisi dei
 * vuoti (passo 257, serie SENZA record): qui la serie e' di
 * giorni CON record. Diverso dalla serie giorni completi
 * (passo 259, tutti gli 8 tipi): qui basta un record.
 *
 * Onesta':
 * - presenza dei record elaborati nella finestra
 *   dichiarata, mai continuita' della fonte ne' valori:
 *   un giorno senza record e' un esito dell'elaborazione
 *   in finestra, non dati persi;
 * - nessuna data valida = null; finestra senza record =
 *   serie 0 dichiarate, non null.
 */
data class GoogleHealthRawRecordDayStreak(
    val longestStreak: Int,
    val longestEndDate: String?,
    val currentStreak: Int,
    val daysWithRecords: Int,
    val daysWithoutRecords: Int,
)

object GoogleHealthRawRecordDayStreakLogic {

    fun analyze(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): GoogleHealthRawRecordDayStreak? {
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
                run += 1
                withRecords += 1
                // Parita' di lunghezza: vince la serie piu' recente.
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
            if (entry.date in datesWithRecords) current += 1 else break
        }
        return GoogleHealthRawRecordDayStreak(
            longestStreak = longest,
            longestEndDate = longestEnd,
            currentStreak = current,
            daysWithRecords = withRecords,
            daysWithoutRecords = entries.size - withRecords,
        )
    }

    fun recordStreakText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val s = analyze(build, dates) ?: return null
        return buildString {
            append("serie giorni con record grezzi:")
            append(" piu' lunga ${s.longestStreak} giorni")
            if (s.longestEndDate != null) append(" fino al ${s.longestEndDate}")
            append(" (parita' -> piu' recente);")
            append(" corrente ${s.currentStreak} giorni;")
            append(" giorni con record ${s.daysWithRecords}, senza record ${s.daysWithoutRecords}")
            append(" (presenza dei record elaborati nella finestra dichiarata, non continuita' della fonte ne' valori)")
        }
    }
}
