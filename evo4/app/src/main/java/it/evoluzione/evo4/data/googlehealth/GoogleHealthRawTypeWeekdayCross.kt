package it.evoluzione.evo4.data.googlehealth

import java.time.DayOfWeek

/**
 * Incrocio tipo x giorno della settimana della copertura grezzi
 * (passo 266, logica pura): per la coppia (tipo, giorno della
 * settimana) con piu' giorni di presenza nella finestra (a
 * parita' vince il tipo in ordine di piano, poi il giorno
 * lunedi'->domenica); numero di coppie tipo/giorno con almeno
 * una presenza e coppie mai presenti.
 *
 * Base = copertura per giorno (passo 256). Diverso
 * dall'andamento settimanale (passo 265, media tipi per giorno
 * della settimana) e dalla frequenza per tipo (passo 265,
 * giorni totali per tipo): qui conta la combinazione.
 *
 * Onesta':
 * - presenza dei record elaborati, mai valori ne' abitudini;
 * - finestra senza date valide = null; nessun tipo presente =
 *   coppia nulla dichiarata nel testo.
 */
data class GoogleHealthRawTypeWeekdayCross(
    val topType: String?,
    val topWeekday: DayOfWeek?,
    val topDays: Int,
    val pairsPresent: Int,
    val pairsTotal: Int,
    val totalDays: Int,
)

object GoogleHealthRawTypeWeekdayCrossLogic {

    private val WEEKDAY_LABELS: Map<DayOfWeek, String> = mapOf(
        DayOfWeek.MONDAY to "lunedi'",
        DayOfWeek.TUESDAY to "martedi'",
        DayOfWeek.WEDNESDAY to "mercoledi'",
        DayOfWeek.THURSDAY to "giovedi'",
        DayOfWeek.FRIDAY to "venerdi'",
        DayOfWeek.SATURDAY to "sabato",
        DayOfWeek.SUNDAY to "domenica",
    )

    fun analyze(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): GoogleHealthRawTypeWeekdayCross? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.isEmpty()) return null
        val weekdaysInWindow = entries.map { java.time.LocalDate.parse(it.date).dayOfWeek }.distinct()
        var topType: String? = null
        var topWeekday: DayOfWeek? = null
        var topDays = 0
        var pairsPresent = 0
        for (type in GoogleHealthApiPlan.DATA_TYPES) {
            for (weekday in DayOfWeek.values()) {
                if (weekday !in weekdaysInWindow) continue
                val count = entries.count {
                    java.time.LocalDate.parse(it.date).dayOfWeek == weekday && type in it.presentTypes
                }
                if (count > 0) pairsPresent++
                if (count > topDays) {
                    topDays = count
                    topType = type
                    topWeekday = weekday
                }
            }
        }
        return GoogleHealthRawTypeWeekdayCross(
            topType = topType,
            topWeekday = topWeekday,
            topDays = topDays,
            pairsPresent = pairsPresent,
            pairsTotal = GoogleHealthApiPlan.DATA_TYPES.size * weekdaysInWindow.size,
            totalDays = entries.size,
        )
    }

    fun crossText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val c = analyze(build, dates) ?: return null
        return buildString {
            append("incrocio tipo/giorno settimana grezzi:")
            if (c.topType != null) {
                append(" coppia piu' presente ${c.topType} il ${WEEKDAY_LABELS[c.topWeekday]} in ${c.topDays} giorni")
            } else {
                append(" nessuna coppia tipo/giorno presente")
            }
            append("; coppie con almeno una presenza ${c.pairsPresent}/${c.pairsTotal}")
            append(" (presenza dei record elaborati per combinazione tipo e giorno della settimana, non abitudini dell'atleta ne' valori)")
        }
    }
}
