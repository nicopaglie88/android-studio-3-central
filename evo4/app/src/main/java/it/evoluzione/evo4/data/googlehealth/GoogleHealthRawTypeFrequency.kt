package it.evoluzione.evo4.data.googlehealth

/**
 * Frequenza per tipo della copertura grezzi (passo 265, logica
 * pura): per ogni tipo del piano, in quanti giorni della finestra
 * e' presente con record elaborati; tipo piu' frequente e meno
 * frequente TRA I PRESENTI (a parita' vince il primo in ordine di
 * piano), quota dello slot tipo/giorno piu' frequente sul totale
 * degli slot presenti, e tipi «abituali» (presenti in piu' della
 * meta' dei giorni della finestra).
 *
 * Base = copertura per giorno (passo 256). Diverso dal dettaglio
 * per tipo (passo 257, righe e date) e dalla co-presenza (passo
 * 264, coppie): qui conta la frequenza di presenza per singolo
 * tipo sull'intera finestra.
 *
 * Onesta':
 * - frequenza della PRESENZA dei record elaborati, mai dei
 *   valori ne' della qualita' della fonte;
 * - un tipo mai presente non e' «il meno frequente»: e' assente,
 *   dichiarato a parte da copertura/dettaglio; qui i mai presenti
 *   sono solo conteggiati;
 * - finestra senza date valide, o nessun tipo mai presente = il
 *   riepilogo dichiara l'assenza invece di inventare un tipo.
 */
data class GoogleHealthRawTypeFrequency(
    val topType: String?,
    val topTypeDays: Int,
    val rarestPresentType: String?,
    val rarestPresentDays: Int,
    val topSharePercent: Int,
    val habitualTypes: List<String>,
    val neverPresentCount: Int,
    val totalDays: Int,
)

object GoogleHealthRawTypeFrequencyLogic {

    fun analyze(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): GoogleHealthRawTypeFrequency? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.isEmpty()) return null
        val plan = GoogleHealthApiPlan.DATA_TYPES
        val daysByType: Map<String, Int> = plan.associateWith { type ->
            entries.count { type in it.presentTypes }
        }
        val totalSlots = daysByType.values.sum()
        var topType: String? = null
        var topDays = 0
        var rarestType: String? = null
        var rarestDays = Int.MAX_VALUE
        for (type in plan) {
            val days = daysByType.getValue(type)
            if (days > topDays) {
                topDays = days
                topType = type
            }
            if (days > 0 && days < rarestDays) {
                rarestDays = days
                rarestType = type
            }
        }
        return GoogleHealthRawTypeFrequency(
            topType = topType,
            topTypeDays = topDays,
            rarestPresentType = rarestType,
            rarestPresentDays = if (rarestType == null) 0 else rarestDays,
            topSharePercent = if (totalSlots == 0) 0 else topDays * 100 / totalSlots,
            habitualTypes = plan.filter { daysByType.getValue(it) * 2 > entries.size },
            neverPresentCount = plan.count { daysByType.getValue(it) == 0 },
            totalDays = entries.size,
        )
    }

    fun frequencyText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val f = analyze(build, dates) ?: return null
        return buildString {
            append("frequenza tipi grezzi:")
            if (f.topType != null) {
                append(" piu' frequente ${f.topType} in ${f.topTypeDays}/${f.totalDays} giorni (${f.topSharePercent}% degli slot presenti)")
                append("; meno frequente tra i presenti ${f.rarestPresentType} in ${f.rarestPresentDays} giorni")
            } else {
                append(" nessun tipo presente nella finestra")
            }
            append("; tipi abituali (oltre meta' dei giorni) ${f.habitualTypes.size}")
            if (f.habitualTypes.isNotEmpty()) append(" (${f.habitualTypes.joinToString(", ")})")
            append("; tipi mai presenti ${f.neverPresentCount}")
            append(" (frequenza della presenza dei record elaborati, non dei valori ne' giudizio sulla fonte)")
        }
    }
}
