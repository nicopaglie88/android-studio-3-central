import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.foodchat.*
import it.evoluzione.evo4.ui.home.*

/**
 * Lotto 684 (E24, metodo B — test di caratterizzazione): congela le
 * regole di dato lato APP cosi' come sono OGGI, sul profilo e sui
 * valori REALI di Nicola. Un lotto futuro che cambia una di queste
 * regole deve rompere questo check PRIMA della consegna, non al
 * collaudo. Le regole lato server (I-DAT-02/03/04) sono congelate dal
 * lotto 683 in migrazione/neon/test_e24_caratterizzazione.py.
 */
fun main() {
    // ---------- I-DAT-05: BMR e formule del dispendio dal Profilo ----------
    // Profilo reale: 88,85 kg (pesata 2026-12-25), 169 cm, nato gennaio
    // 1988 -> 38 anni al 2026-12-27, M. Mifflin-St Jeor:
    // 10*88,85 + 6,25*169 - 5*38 + 5 = 1759,75 kcal.
    val bal = computeEnergyBalance(88.85, 169, 1988, "M", "2026-12-27", 720, 800.0)
    check(bal != null && kotlin.math.abs(bal.bmrKcal - 1759.75) < 0.01) {
        "I-DAT-05 BMR Mifflin dal profilo reale = 1759,75: $bal" }
    check(bal != null && kotlin.math.abs(bal.soFarKcal - (1759.75 * 720.0 / 1440.0 + 800.0)) < 0.01) {
        "I-DAT-05 consumate finora = BMR pro-rata (720 min) + attive: ${bal?.soFarKcal}" }
    check(bal != null && kotlin.math.abs(bal.projectedKcal - (1759.75 + 800.0)) < 0.01) {
        "I-DAT-05 presunte = BMR intero + attive (obiettivo del Diario): ${bal?.projectedKcal}" }
    check(computeEnergyBalance(88.85, 169, 1988, "M", "2026-12-27", 720, null) == null) {
        "I-DAT-05 senza attive reali: bilancio null (N/D onesto), mai attive inventate" }
    check(computeEnergyBalance(null, 169, 1988, "M", "2026-12-27", 720, 800.0) == null) {
        "I-DAT-05 senza peso: bilancio null, mai un BMR inventato" }
    check(ageYearsAt(1988, "2026-12-27") == 38) { "I-DAT-05 eta' per anno: 2026-1988 = 38" }

    // ---------- I-DAT-01: schermate con data aprono/ritornano su oggi ----------
    check(HomeDateLogic.dateToLoadOnResume("2026-12-25", "2026-12-27", "2026-12-25") == "2026-12-27") {
        "I-DAT-01 resume su un giorno passato: si torna a oggi" }
    check(HomeDateLogic.dateToLoadOnResume("2026-12-26", "2026-12-27", "2026-12-26") == "2026-12-27") {
        "I-DAT-01 app rimasta in memoria a cavallo di mezzanotte: si torna a oggi" }
    check(HomeDateLogic.dateToLoadOnResume("2026-12-27", "2026-12-27", "2026-12-27") == "2026-12-27") {
        "I-DAT-01 stesso giorno: nessun reset, navigazione libera" }
    check(HomeDateLogic.dateToLoadOnResume(null, "2026-12-27", null) == "2026-12-27") {
        "I-DAT-01 nessuna selezione: oggi" }

    // ---------- I-DAS-02: solo il giorno guardato; ripiego solo CORPO/BIA ----------
    fun snap(date: String, src: String, vararg v: Pair<String, Double>) = DaySnapshot.from(
        v.map { DailyValueRecord(it.first, date, it.second, null, src) }, date)
    // Forma reale 2026-12-26 (verifica remota): ieri allenamento e salute
    // pieni; oggi solo passi/kcal; corpo BIA di ieri.
    val dIeri = snap("2026-12-26", "health_connect",
        "steps" to 19678.0, "distance_km" to 13.6, "total_calories_kcal" to 3400.0,
        "cardio_training_min" to 110.0, "strength_training_min" to 120.0,
        "resting_hr_bpm" to 62.0, "hrv_ms" to 70.0, "respiratory_rate" to 17.2,
        "sleep_duration_min" to 420.0, "sleep_efficiency" to 88.0)
    val dOggi = snap("2026-12-27", "health_connect", "steps" to 6350.0, "distance_km" to 4.4)
    val corpo = snap("2026-12-26", "zepp",
        "weight_kg" to 88.85, "fat_percent" to 22.7, "muscle_mass_calc_kg" to 57.9,
        "water_percent" to 49.8, "bone_mass_kg" to 3.5, "visceral_fat" to 11.0, "bmr_kcal" to 1863.0)
    val dash = buildDashboard(listOf(dIeri, dOggi, corpo), "2026-12-27",
        DayDiary("2026-12-27", emptyList()), null)
    val att = dash.sections.first { it.title == "ATTIVITÀ" }
    check(att.big.first { it.label == "Passi" }.valueText == "6.350") {
        "I-DAS-02 passi di OGGI (6.350), mai quelli di ieri: ${att.big}" }
    check(att.rows.first { it.label == "Ore attive" }.valueText == "N/D") {
        "I-DAS-02 oggi senza allenamento: Ore attive N/D, mai le 3h50 di ieri" }
    check(dash.sections.first { it.title == "SALUTE" }.rows.all { it.valueText == "N/D" }) {
        "I-DAS-02 SALUTE di oggi vuota: tutto N/D (niente valori di ieri)" }
    check(dash.sections.first { it.title == "SONNO" }.big.all { it.valueText == "N/D" }) {
        "I-DAS-02 SONNO di oggi vuoto: N/D, mai la notte di ieri" }
    val corpoSec = dash.sections.first { it.title == "CORPO" }
    check(corpoSec.big.first { it.label == "Peso" }.valueText == "88,9 kg") {
        "I-DAS-02 CORPO: ripiego ultimo valore BIA conservato (unica eccezione): ${corpoSec.big}" }

    // ---------- I-DIA-04: pasto e quantita' gia' dati non si richiedono ----------
    val catalog = listOf(
        FoodItemRecord("yogurt greco", 150.0, "g", 97.0, 9.0, 5.0, 0.4, null, null),
        FoodItemRecord("pollo", 100.0, "g", 110.0, 22.0, 0.0, 2.0, null, null))
    // Pasto fissato dal pannello (Colazione) e testo che nomina un ALTRO
    // pasto: vince il fissato, la parola-pasto non diventa un cibo.
    val fixed = parseFoodChatWithMeal("200g di yogurt greco a pranzo", catalog, fixedMealType = "breakfast")
    check(fixed.mealType == "breakfast" && !fixed.mealMissing) {
        "I-DIA-04 pasto fissato dal pannello vince sul testo: ${fixed.mealType}" }
    check(fixed.parse.lines.size == 1 && fixed.parse.lines[0].quantityG == 200.0) {
        "I-DIA-04 quantita' scritta (200 g) conservata nella proposta: ${fixed.parse.lines}" }
    check(fixed.parse.lines[0].quantityWasProposed == false) {
        "I-DIA-04 quantita' data da Nicola: NON segnata come proposta da richiedere" }
    // Senza pasto fissato e senza parola-pasto: il pasto si chiede (onesto).
    val missing = parseFoodChatWithMeal("200g di pollo", catalog)
    check(missing.mealMissing && missing.mealType == null) {
        "I-DIA-04 senza pasto dato: mealMissing dichiarato, mai inventato" }

    println("CaratterizzazioneE24Check OK: I-DAT-05 (BMR/formule sul profilo reale), I-DAT-01 (oggi), I-DAS-02 (giorno solo + ripiego BIA), I-DIA-04 (pasto/quantita' fissati)")
}
