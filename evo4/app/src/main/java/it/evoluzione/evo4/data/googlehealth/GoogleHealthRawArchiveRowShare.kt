package it.evoluzione.evo4.data.googlehealth

/**
 * Composizione dell'archivio grezzi per righe (passo 267,
 * logica pura): per i tipi del piano, quante righe deduplicate
 * dell'archivio appartengono a ciascun tipo; tipo con piu'
 * righe (a parita' vince il primo in ordine di piano) e sua
 * quota percentuale sul totale righe del piano; tipi del piano
 * con zero righe.
 *
 * Base = rowsByDataType del build (passo 251). Diverso dalla
 * frequenza per tipo (passo 265, GIORNI di presenza): qui conta
 * il volume di righe in archivio, che include anche righe fuori
 * dalla finestra dei giorni valutati.
 *
 * Onesta':
 * - righe deduplicate dell'archivio, mai valori ne' qualita'
 *   della fonte: un tipo intraday ha naturalmente piu' righe
 *   di un tipo giornaliero, il testo non lo spaccia per merito;
 * - i tipi solo-archivio (total-calories) non entrano nel
 *   totale: non sono nel piano app, restano dichiarati a parte;
 * - archivio senza righe del piano = quote nulle dichiarate,
 *   nessun tipo dominante inventato.
 */
data class GoogleHealthRawArchiveRowShare(
    val topType: String?,
    val topRows: Int,
    val topSharePercent: Int,
    val totalPlanRows: Int,
    val zeroRowTypes: List<String>,
)

object GoogleHealthRawArchiveRowShareLogic {

    fun analyze(build: GoogleHealthRawImportBuild): GoogleHealthRawArchiveRowShare {
        val plan = GoogleHealthApiPlan.DATA_TYPES
        val total = plan.sumOf { build.rowsByDataType[it] ?: 0 }
        var topType: String? = null
        var topRows = 0
        for (type in plan) {
            val rows = build.rowsByDataType[type] ?: 0
            if (rows > topRows) {
                topRows = rows
                topType = type
            }
        }
        return GoogleHealthRawArchiveRowShare(
            topType = topType,
            topRows = topRows,
            topSharePercent = if (total == 0) 0 else topRows * 100 / total,
            totalPlanRows = total,
            zeroRowTypes = plan.filter { (build.rowsByDataType[it] ?: 0) == 0 },
        )
    }

    fun shareText(build: GoogleHealthRawImportBuild): String {
        val s = analyze(build)
        return buildString {
            append("composizione archivio grezzi per righe:")
            if (s.topType != null) {
                append(" tipo con piu' righe ${s.topType} con ${s.topRows} righe (${s.topSharePercent}% delle ${s.totalPlanRows} righe dei tipi del piano)")
            } else {
                append(" nessuna riga dei tipi del piano in archivio (${s.totalPlanRows} righe)")
            }
            append("; tipi del piano senza righe ${s.zeroRowTypes.size}")
            if (s.zeroRowTypes.isNotEmpty()) append(" (${s.zeroRowTypes.joinToString(", ")})")
            append(" (righe deduplicate in archivio, anche fuori finestra: volume di righe, non valori ne' qualita' della fonte)")
        }
    }
}
