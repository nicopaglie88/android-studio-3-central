package it.evoluzione.evo4.data.googlehealth

/**
 * Debutti dei tipi grezzi (passo 274, logica pura): per
 * ogni tipo del piano, data di debutto = primo giorno della
 * finestra in cui il tipo e' presente tra i record
 * elaborati; debutti per giorno, giorno con piu' debutti
 * (parita' -> primo in ordine cronologico), tipi debuttati
 * il primo giorno della finestra e tipi mai presenti.
 *
 * Base = copertura per giorno (passo 256). Diverso dalla
 * prima comparsa per tipo (passo 262, che dichiara per
 * tipo la data e i giorni dall'inizio): qui l'unita' e'
 * il GIORNO di debutto e la sua concentrazione.
 *
 * Onesta':
 * - debutto nella finestra dichiarata, mai inizio della
 *   fonte ne' prima comparsa assoluta del tipo;
 * - tipo mai presente = nessun debutto, conteggiato a
 *   parte, mai una data inventata;
 * - nessuna data valida = null.
 */
data class GoogleHealthRawTypeDebuts(
    val debutDateByType: Map<String, String>,
    val debutsByDate: Map<String, Int>,
    val maxDebutDate: String?,
    val maxDebutsInOneDay: Int,
    val debutsOnFirstDay: Int,
    val typesAppeared: Int,
    val typesNeverAppeared: Int,
)

object GoogleHealthRawTypeDebutsLogic {

    fun analyze(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): GoogleHealthRawTypeDebuts? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.isEmpty()) return null
        val debutByType = linkedMapOf<String, String>()
        val debutsByDate = linkedMapOf<String, Int>()
        for (entry in entries) {
            var newToday = 0
            for (type in entry.presentTypes) {
                if (type !in debutByType) {
                    debutByType[type] = entry.date
                    newToday++
                }
            }
            if (newToday > 0) debutsByDate[entry.date] = newToday
        }
        var maxDate: String? = null
        var maxCount = 0
        for ((date, count) in debutsByDate) {
            if (count > maxCount) {
                maxCount = count
                maxDate = date
            }
        }
        val firstDate = entries.first().date
        return GoogleHealthRawTypeDebuts(
            debutDateByType = debutByType,
            debutsByDate = debutsByDate,
            maxDebutDate = maxDate,
            maxDebutsInOneDay = maxCount,
            debutsOnFirstDay = debutsByDate[firstDate] ?: 0,
            typesAppeared = debutByType.size,
            typesNeverAppeared = GoogleHealthApiPlan.DATA_TYPES.size - debutByType.size,
        )
    }

    fun debutsText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val s = analyze(build, dates) ?: return null
        return buildString {
            append("debutti tipi grezzi: ${s.typesAppeared} tipi debuttati in finestra, ${s.typesNeverAppeared} mai presenti")
            append("; debutti il primo giorno ${s.debutsOnFirstDay}")
            if (s.maxDebutDate != null) {
                append("; giorno con piu' debutti ${s.maxDebutDate} (${s.maxDebutsInOneDay}, parita' -> primo giorno)")
            } else {
                append("; nessun debutto in finestra")
            }
            append(" (debutto = prima presenza nella finestra dichiarata, non inizio della fonte ne' prima comparsa assoluta)")
        }
    }
}
