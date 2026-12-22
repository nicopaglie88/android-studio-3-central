package it.evoluzione.evo4.data.googlehealth

/**
 * Tipo piu' presente nei giorni feriali e nel weekend,
 * separatamente (passo 269, logica pura): per ogni gruppo di
 * giorni della finestra (feriali lun-ven / weekend sab-dom),
 * per ogni tipo del piano i giorni di presenza nel gruppo;
 * tipo piu' presente del gruppo (a parita' vince il primo in
 * ordine di piano), con i suoi giorni di presenza.
 *
 * Base = copertura per giorno (passo 256). Diverso dal
 * confronto weekend/feriali (passo 266, medie del NUMERO di
 * tipi per giorno) e dall'incrocio tipo x giorno settimana
 * (passo 266, singolo giorno della settimana): qui conta
 * QUALE tipo domina ciascun gruppo.
 *
 * Onesta':
 * - presenza dei record elaborati per gruppo, mai abitudini
 *   dell'atleta ne' valori: un tipo piu' presente nel weekend
 *   e' un fatto dell'elaborazione, non un giudizio;
 * - un gruppo senza giorni nella finestra, o senza alcun
 *   tipo presente, e' dichiarato null nel dato e nel testo:
 *   nessun tipo inventato;
 * - nessuna data valida = null.
 */
data class GoogleHealthRawWeekendTypeCross(
    val weekdayDays: Int,
    val weekendDays: Int,
    val weekdayTopType: String?,
    val weekdayTopDays: Int,
    val weekendTopType: String?,
    val weekendTopDays: Int,
)

object GoogleHealthRawWeekendTypeCrossLogic {

    private fun topType(
        entries: List<GoogleHealthRawDayCoverageEntry>,
    ): Pair<String?, Int> {
        var top: String? = null
        var topDays = 0
        for (type in GoogleHealthApiPlan.DATA_TYPES) {
            val days = entries.count { type in it.presentTypes }
            if (days > topDays) {
                topDays = days
                top = type
            }
        }
        return top to topDays
    }

    fun analyze(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): GoogleHealthRawWeekendTypeCross? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.isEmpty()) return null
        val weekday = entries.filter {
            val dow = java.time.LocalDate.parse(it.date).dayOfWeek
            dow != java.time.DayOfWeek.SATURDAY && dow != java.time.DayOfWeek.SUNDAY
        }
        val weekend = entries.filter {
            val dow = java.time.LocalDate.parse(it.date).dayOfWeek
            dow == java.time.DayOfWeek.SATURDAY || dow == java.time.DayOfWeek.SUNDAY
        }
        val (wdType, wdDays) = topType(weekday)
        val (weType, weDays) = topType(weekend)
        return GoogleHealthRawWeekendTypeCross(
            weekdayDays = weekday.size,
            weekendDays = weekend.size,
            weekdayTopType = wdType,
            weekdayTopDays = wdDays,
            weekendTopType = weType,
            weekendTopDays = weDays,
        )
    }

    fun crossText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val s = analyze(build, dates) ?: return null
        return buildString {
            append("tipo dominante per gruppo di giorni grezzi:")
            if (s.weekdayDays == 0) {
                append(" nessun giorno feriale in finestra")
            } else if (s.weekdayTopType != null) {
                append(" feriali (${s.weekdayDays} giorni) ${s.weekdayTopType} presente in ${s.weekdayTopDays}")
            } else {
                append(" feriali (${s.weekdayDays} giorni) nessun tipo presente")
            }
            append(";")
            if (s.weekendDays == 0) {
                append(" nessun giorno di weekend in finestra")
            } else if (s.weekendTopType != null) {
                append(" weekend (${s.weekendDays} giorni) ${s.weekendTopType} presente in ${s.weekendTopDays}")
            } else {
                append(" weekend (${s.weekendDays} giorni) nessun tipo presente")
            }
            append(" (presenza dei record elaborati per gruppo, non abitudini ne' valori)")
        }
    }
}
