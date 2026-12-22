package it.evoluzione.evo4.data.googlehealth

/**
 * Densita' di righe per giorno presente, per tipo (passo 268,
 * logica pura): per ogni tipo del piano presente in almeno un
 * giorno della finestra, righe deduplicate in archivio divise
 * per i giorni di presenza nella finestra; tipo con densita'
 * piu' alta e tipo con densita' piu' bassa TRA I PRESENTI
 * (a parita' vince il primo in ordine di piano).
 *
 * Base = rowsByDataType del build (passo 251) + copertura per
 * giorno (passo 256). Diverso dalla composizione per righe
 * (passo 267, quota sul totale): qui il volume e' rapportato
 * ai giorni in cui il tipo e' effettivamente presente.
 *
 * Onesta':
 * - densita' = volume di righe per giorno presente, mai
 *   valori ne' qualita' della fonte: un tipo intraday ha
 *   naturalmente piu' righe al giorno di un tipo giornaliero;
 * - le righe in archivio possono includere giorni fuori
 *   finestra: la densita' e' dichiarata come rapporto
 *   archivio/giorni-in-finestra, non come misura esatta del
 *   giorno singolo;
 * - tipi mai presenti nella finestra sono esclusi dal
 *   confronto e solo conteggiati: nessuna densita' inventata.
 */
data class GoogleHealthRawTypeRowDensity(
    val topType: String?,
    val topDensity: Double,
    val lowType: String?,
    val lowDensity: Double,
    val presentTypes: Int,
    val absentTypes: Int,
)

object GoogleHealthRawTypeRowDensityLogic {

    fun analyze(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): GoogleHealthRawTypeRowDensity? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.isEmpty()) return null
        var topType: String? = null
        var topDensity = 0.0
        var lowType: String? = null
        var lowDensity = Double.MAX_VALUE
        var present = 0
        for (type in GoogleHealthApiPlan.DATA_TYPES) {
            val days = entries.count { type in it.presentTypes }
            if (days == 0) continue
            present++
            val density = (build.rowsByDataType[type] ?: 0).toDouble() / days
            if (density > topDensity) {
                topDensity = density
                topType = type
            }
            if (density < lowDensity) {
                lowDensity = density
                lowType = type
            }
        }
        return GoogleHealthRawTypeRowDensity(
            topType = topType,
            topDensity = if (topType == null) 0.0 else topDensity,
            lowType = lowType,
            lowDensity = if (lowType == null) 0.0 else lowDensity,
            presentTypes = present,
            absentTypes = GoogleHealthApiPlan.DATA_TYPES.size - present,
        )
    }

    private fun fmt(value: Double): String =
        String.format(java.util.Locale.ITALY, "%.1f", value)

    fun densityText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val s = analyze(build, dates) ?: return null
        return buildString {
            append("densita' righe grezzi per giorno presente:")
            if (s.topType != null) {
                append(" piu' denso ${s.topType} con ${fmt(s.topDensity)} righe/giorno")
                append("; meno denso ${s.lowType} con ${fmt(s.lowDensity)} righe/giorno")
            } else {
                append(" nessun tipo presente nella finestra")
            }
            append("; tipi assenti esclusi ${s.absentTypes}")
            append(" (righe deduplicate in archivio rapportate ai giorni di presenza in finestra: volume, non valori ne' qualita' della fonte)")
        }
    }
}
