package it.evoluzione.evo4.ui.sessioni

import java.time.LocalDate

/**
 * BASE FC A RIPOSO per l'analisi sforzo (passo 411, fronte 7 — chiude
 * l'anello dichiarato aperto ai passi 408/409/410: la base era «dichiarata
 * dal chiamante» ma nessun chiamante la forniva, quindi non compariva mai).
 * Calcolo puro dai valori giornalieri REALI locali (chiave resting_hr_bpm,
 * gli stessi che alimentano l'analisi del mattino):
 * - finestra: i [WINDOW_DAYS] giorni PRIMA del giorno della sessione,
 *   il giorno stesso e' escluso (la sua FC a riposo non e' ancora un dato
 *   chiuso e non deve contaminare la base);
 * - servono almeno [MIN_DAYS] giorni distinti con un valore plausibile
 *   ([MIN_PLAUSIBLE_BPM]..[MAX_PLAUSIBLE_BPM] bpm): sotto, base = null e
 *   l'analisi sforzo resta senza base dichiarata, mai stimata;
 * - piu' valori nello stesso giorno: conta la loro media (un giorno = un
 *   voto); date illeggibili o valori fuori banda sono scartati, mai
 *   corretti in silenzio;
 * - base = media delle medie giornaliere, arrotondata all'intero.
 */
object RestingHrBaseLogic {
    const val WINDOW_DAYS: Int = 28
    const val MIN_DAYS: Int = 7
    const val MIN_PLAUSIBLE_BPM: Double = 30.0
    const val MAX_PLAUSIBLE_BPM: Double = 120.0

    fun baseFromDailyValues(values: List<Pair<String, Double>>, sessionDateIso: String): Int? {
        val sessionDate = runCatching { LocalDate.parse(sessionDateIso) }.getOrNull() ?: return null
        val from = sessionDate.minusDays(WINDOW_DAYS.toLong())
        val byDay = values.mapNotNull { (iso, v) ->
            val d = runCatching { LocalDate.parse(iso) }.getOrNull() ?: return@mapNotNull null
            if (v.isNaN() || v < MIN_PLAUSIBLE_BPM || v > MAX_PLAUSIBLE_BPM) return@mapNotNull null
            if (d.isBefore(from) || !d.isBefore(sessionDate)) return@mapNotNull null
            d to v
        }.groupBy({ it.first }, { it.second }).mapValues { it.value.average() }
        if (byDay.size < MIN_DAYS) return null
        return Math.round(byDay.values.average()).toInt()
    }
}
