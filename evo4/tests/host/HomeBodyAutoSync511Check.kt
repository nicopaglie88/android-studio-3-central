import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.home.*

/**
 * Lotti 510/511 (correzione innesco storico corpo, collaudo
 * 2026-12-24 20:51): logica pura dell'innesco automatico dello
 * scarico storico all'apertura della Home.
 * - CORPO vuoto (nessun BIA locale) + remoto collegato = parte;
 * - ultimo BIA del 2026-12-15, oggi 2026-12-24 (9 giorni, banda
 *   rossa) = parte; a 7 giorni esatti NON parte (banda gialla);
 *   a 3 giorni non parte;
 * - giorno a composizione zero (impedenza fallita) NON conta
 *   come rilevazione BIA: resta l'ultimo reale del 15/12;
 * - remoto non collegato o gia' tentato in sessione = mai.
 */
fun main() {
    fun snap(date: String, src: String, vararg v: Pair<String, Double>) = DaySnapshot.from(
        v.map { DailyValueRecord(it.first, date, it.second, null, src) }, date)
    val today = "2026-12-24"
    val bia15 = snap("2026-12-15", "zepp_scale",
        "fat_percent" to 31.7, "muscle_mass_calc_kg" to 51.7, "water_percent" to 48.7,
        "bone_mass_kg" to 3.1, "visceral_fat" to 14.0)
    val zero24 = snap(today, "zepp_scale",
        "weight_kg" to 89.0, "fat_percent" to 0.0, "water_percent" to 0.0, "visceral_fat" to 0.0)
    val bia21 = snap("2026-12-21", "zepp_scale", "fat_percent" to 31.0)

    check(HomeBodyAutoSyncLogic.latestBiaDate(listOf(bia15, zero24)) == "2026-12-15") {
        "lo zero di oggi non conta come BIA: ${HomeBodyAutoSyncLogic.latestBiaDate(listOf(bia15, zero24))}" }
    check(HomeBodyAutoSyncLogic.latestBiaDate(listOf(zero24)) == null) {
        "solo giorno zero = nessun BIA locale" }
    check(HomeBodyAutoSyncLogic.latestBiaDate(emptyList()) == null) { "vuoto = null" }

    check(HomeBodyAutoSyncLogic.shouldTrigger(true, false, null, today)) {
        "CORPO vuoto + remoto: parte" }
    check(HomeBodyAutoSyncLogic.shouldTrigger(true, false, "2026-12-15", today)) {
        "BIA di 9 giorni (rosso): parte" }
    check(!HomeBodyAutoSyncLogic.shouldTrigger(true, false, "2026-12-17", today)) {
        "BIA di 7 giorni esatti (giallo): non parte" }
    check(!HomeBodyAutoSyncLogic.shouldTrigger(true, false, "2026-12-21", today)) {
        "BIA di 3 giorni: non parte" }
    check(HomeBodyAutoSyncLogic.latestBiaDate(listOf(bia21)) == "2026-12-21") { "ultimo BIA recente" }
    check(!HomeBodyAutoSyncLogic.shouldTrigger(false, false, null, today)) {
        "remoto non collegato: mai" }
    check(!HomeBodyAutoSyncLogic.shouldTrigger(true, true, null, today)) {
        "gia' tentato in sessione: mai due volte" }
    check(!HomeBodyAutoSyncLogic.shouldTrigger(true, false, "data-non-valida", "anche-questa-no")) {
        "oggi non valido: non parte" }
    println("HomeBodyAutoSync511Check OK")
}
