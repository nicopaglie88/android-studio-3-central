package it.evoluzione.evo4.data.googlehealth

/**
 * Intervallo e densita' per tipo grezzi (passo 272, logica
 * pura): per ogni tipo del piano presente nella finestra,
 * primo e ultimo giorno di presenza, ampiezza del suo
 * intervallo (estremi inclusi), giorni di presenza dentro
 * l'intervallo e densita' %; tipo con intervallo piu' ampio
 * e tipo piu' denso nel proprio intervallo (parita' ->
 * ordine di piano); tipi mai presenti conteggiati.
 *
 * Base = copertura per giorno (passo 256). Diverso
 * dall'intervallo coperto complessivo (passo 271, tutti i
 * tipi insieme), dalla prima comparsa (passo 262, solo data
 * iniziale) e dalla densita' righe (passo 268, righe/giorno):
 * qui intervallo e densita' sono PER TIPO.
 *
 * Onesta':
 * - presenza dei record elaborati per tipo, mai valori ne'
 *   continuita' della fonte per quel tipo;
 * - nessun tipo presente nella finestra = null dichiarato;
 * - un tipo presente un solo giorno ha intervallo 1 e
 *   densita' 100%, dichiarati come tali.
 */
data class GoogleHealthRawTypeSpanEntry(
    val dataType: String,
    val firstDate: String,
    val lastDate: String,
    val spanDays: Int,
    val presentDays: Int,
    val densityPercent: Double,
)

data class GoogleHealthRawTypeSpan(
    val entries: List<GoogleHealthRawTypeSpanEntry>,
    val widest: GoogleHealthRawTypeSpanEntry,
    val densest: GoogleHealthRawTypeSpanEntry,
    val neverPresentCount: Int,
)

object GoogleHealthRawTypeSpanLogic {

    fun analyze(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): GoogleHealthRawTypeSpan? {
        val dayEntries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (dayEntries.isEmpty()) return null
        val spans = mutableListOf<GoogleHealthRawTypeSpanEntry>()
        for (type in GoogleHealthApiPlan.DATA_TYPES) {
            val indexes = dayEntries.indices.filter { type in dayEntries[it].presentTypes }
            if (indexes.isEmpty()) continue
            val spanDays = indexes.last() - indexes.first() + 1
            spans += GoogleHealthRawTypeSpanEntry(
                dataType = type,
                firstDate = dayEntries[indexes.first()].date,
                lastDate = dayEntries[indexes.last()].date,
                spanDays = spanDays,
                presentDays = indexes.size,
                densityPercent = indexes.size.toDouble() * 100.0 / spanDays,
            )
        }
        if (spans.isEmpty()) return null
        val widest = spans.maxWithOrNull(
            compareBy<GoogleHealthRawTypeSpanEntry> { it.spanDays }
                .thenBy { -GoogleHealthApiPlan.DATA_TYPES.indexOf(it.dataType) }
        )!!
        val densest = spans.maxWithOrNull(
            compareBy<GoogleHealthRawTypeSpanEntry> { it.densityPercent }
                .thenBy { -GoogleHealthApiPlan.DATA_TYPES.indexOf(it.dataType) }
        )!!
        return GoogleHealthRawTypeSpan(
            entries = spans,
            widest = widest,
            densest = densest,
            neverPresentCount = GoogleHealthApiPlan.DATA_TYPES.size - spans.size,
        )
    }

    private fun fmt(value: Double): String =
        String.format(java.util.Locale.ITALY, "%.1f", value)

    fun typeSpanText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val s = analyze(build, dates) ?: return null
        return buildString {
            append("intervallo per tipo grezzi: piu' ampio ${s.widest.dataType} ${s.widest.spanDays} giorni (dal ${s.widest.firstDate} al ${s.widest.lastDate}, presente ${s.widest.presentDays})")
            append("; piu' denso nel proprio intervallo ${s.densest.dataType} ${fmt(s.densest.densityPercent)}%")
            append("; tipi mai presenti ${s.neverPresentCount}")
            append(" (presenza dei record elaborati per tipo nel proprio intervallo, non valori ne' continuita' della fonte)")
        }
    }
}
