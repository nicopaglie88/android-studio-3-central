package it.evoluzione.evo4.data.googlehealth

/**
 * Distribuzione dei giorni per numero di tipi presenti grezzi
 * (passo 263, logica pura): per ogni possibile conteggio
 * 0..8, quanti giorni della finestra hanno esattamente quel
 * numero di tipi del piano con record elaborati; conteggio
 * modale (a parita' vince il conteggio tipi piu' piccolo).
 *
 * Base = copertura per giorno (passo 256). Diverso dal miglior
 * giorno (passo 259, un solo giorno) e dalla copertura
 * cumulativa (passo 261): qui e' la FORMA dell'intera finestra.
 *
 * Onesta':
 * - distribuzione della presenza dei record elaborati, mai
 *   dei valori ne' della qualita' delle misure;
 * - giorno a 0 tipi = nessun record elaborato quel giorno,
 *   esito dell'elaborazione, non dati persi dichiarati;
 * - finestra senza date valide = null.
 */
data class GoogleHealthRawDayCountDistribution(
    val daysByTypeCount: Map<Int, Int>,
    val modalTypeCount: Int,
    val totalDays: Int,
)

object GoogleHealthRawDayCountDistributionLogic {

    fun analyze(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): GoogleHealthRawDayCountDistribution? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.isEmpty()) return null
        val total = GoogleHealthApiPlan.DATA_TYPES.size
        val byCount = (0..total).associateWith { k -> entries.count { it.presentTypes.size == k } }
        val modal = byCount.entries
            .filter { it.value > 0 }
            .maxWithOrNull(compareBy<Map.Entry<Int, Int>> { it.value }.thenBy { -it.key })!!.key
        return GoogleHealthRawDayCountDistribution(byCount, modal, entries.size)
    }

    fun distributionText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val d = analyze(build, dates) ?: return null
        val total = GoogleHealthApiPlan.DATA_TYPES.size
        val parts = d.daysByTypeCount.entries
            .filter { it.value > 0 }
            .joinToString(", ") { "${it.key} tipi: ${it.value} giorni" }
        return buildString {
            append("distribuzione giorni grezzi per tipi presenti: $parts")
            append("; conteggio piu' frequente ${d.modalTypeCount}/$total tipi")
            append(" (presenza dei record elaborati nella finestra, non valori ne' qualita' delle misure)")
        }
    }
}
