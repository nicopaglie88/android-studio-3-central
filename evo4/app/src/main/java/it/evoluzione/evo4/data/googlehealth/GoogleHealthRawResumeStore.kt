package it.evoluzione.evo4.data.googlehealth

/**
 * Persistenza della RIPRESA grezzi tra un RIAVVIO e l'altro
 * (passo 419, fronte 1: anello residuo del passo 418).
 *
 * Il custode di ripresa (passo 418) viveva solo in memoria nel
 * ViewModel: un parziale conservato andava perso se l'app veniva
 * chiusa (dal sistema o da Nicola) prima del giro successivo, e il
 * giro ripartiva da pagina 1 rileggendo pagine gia' persistite.
 * Qui il parziale viene ridotto al MINIMO necessario alla ripresa
 * e serializzato in una sola riga:
 * - pagine gia' lette (pagesUsed) e pagina del fallimento
 *   (failedPage): da sole decidono la pagina di ripartenza
 *   ([GoogleHealthRawResumePlan.resumeStartPage]);
 * - stato del fallimento e riepilogo dichiarato, per onesta'
 *   del riepilogo del giro ripreso;
 * - la finestra (date ISO, in ordine): la ripresa vale SOLO per
 *   la stessa finestra (regola del passo 418).
 * La build delle pagine lette NON viaggia qui: e' gia' persistita
 * dal chiamante via applyGoogleHealth idempotente (passo 416).
 *
 * Regole oneste:
 * - si serializza SOLO un parziale coerente (piano 417): ogni
 *   altro esito produce null = «nessun record» (il chiamante
 *   cancella il record salvato, mai una ripresa stantia);
 * - il parse e' tollerante e RIVALIDA la coerenza: formato guasto,
 *   conteggi incoerenti (pagesUsed != failedPage - 1), stato
 *   ignoto, date non ISO o finestra vuota = nessun record, mai
 *   un'eccezione e mai una ripresa presunta;
 * - nessun token o segreto viaggia nel record: solo conteggi,
 *   stato tecnico e date della finestra.
 */

/** Record minimo serializzabile di un giro grezzi parziale. */
data class GoogleHealthRawResumeRecord(
    val dates: List<String>,
    val pagesUsed: Int,
    val failedPage: Int,
    val state: GoogleHealthRawReadState,
    val summary: String,
) {
    /** Esito ricostruito per il piano di ripresa: build nulla (gia' persistita a parte). */
    fun toResult(): GoogleHealthRawReadResult = GoogleHealthRawReadResult(
        state = state,
        failure = null,
        build = null,
        pagesUsed = pagesUsed,
        truncated = false,
        summary = summary,
        partial = true,
        failedPage = failedPage,
    )
}

/**
 * Porta di persistenza iniettata nel ViewModel (passo 419):
 * l'implementazione Android (SharedPreferences) vive in
 * MainActivity; su host e senza cablaggio resta null e la ripresa
 * resta solo in memoria, come al passo 418 — mai presunta.
 */
interface GoogleHealthRawResumePersistence {
    fun load(slot: String): String?
    fun save(slot: String, record: String?)
}

object GoogleHealthRawResumeStore {

    /** Slot dei due giri: breve e storico hanno finestre e custodi separati (passo 418). */
    const val SLOT_SHORT: String = "short"
    const val SLOT_HISTORY: String = "history"

    private const val VERSION: String = "v1"
    private val DATE_SHAPE = Regex("""\d{4}-\d{2}-\d{2}""")

    /**
     * Serializza l'esito [result] sulla finestra [dates] SOLO se e'
     * un parziale coerente da cui si puo' riprendere; altrimenti
     * null (nessuna ripresa da conservare).
     */
    fun serialize(result: GoogleHealthRawReadResult, dates: List<String>): String? {
        if (GoogleHealthRawResumePlan.resumeStartPage(result) == null) return null
        if (dates.isEmpty() || dates.any { !DATE_SHAPE.matches(it) }) return null
        if (result.summary.isBlank()) return null
        val failed = result.failedPage ?: return null
        val fields = mutableListOf(
            VERSION,
            result.pagesUsed.toString(),
            failed.toString(),
            result.state.name,
            dates.size.toString(),
        )
        dates.forEach { fields += escapeField(it) }
        fields += escapeField(result.summary)
        return fields.joinToString("|")
    }

    /** Parse tollerante + rivalidazione: record guasto o incoerente = null. */
    fun parse(raw: String?): GoogleHealthRawResumeRecord? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.split("|")
        if (parts.size < 6 || parts[0] != VERSION) return null
        val pagesUsed = parts[1].toIntOrNull() ?: return null
        val failedPage = parts[2].toIntOrNull() ?: return null
        val state = runCatching { GoogleHealthRawReadState.valueOf(parts[3]) }.getOrNull() ?: return null
        if (state == GoogleHealthRawReadState.OK) return null
        val datesCount = parts[4].toIntOrNull() ?: return null
        if (datesCount <= 0 || parts.size != 5 + datesCount + 1) return null
        val dates = (0 until datesCount).map { unescapeField(parts[5 + it]) }
        if (dates.any { !DATE_SHAPE.matches(it) }) return null
        val summary = unescapeField(parts[5 + datesCount])
        if (summary.isBlank()) return null
        val record = GoogleHealthRawResumeRecord(dates, pagesUsed, failedPage, state, summary)
        // Rivalidazione col piano stesso: solo un parziale coerente torna.
        if (GoogleHealthRawResumePlan.resumeStartPage(record.toResult()) == null) return null
        return record
    }

    private fun escapeField(value: String): String =
        value.replace("%", "%25").replace("|", "%7C").replace("\n", "%0A").replace("\r", "%0D")

    private fun unescapeField(value: String): String =
        value.replace("%0D", "\r").replace("%0A", "\n").replace("%7C", "|").replace("%25", "%")
}
