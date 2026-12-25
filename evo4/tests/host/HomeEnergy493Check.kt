import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.home.*
import it.evoluzione.evo4.ui.impostazioni.*

/**
 * Lotto 493 (pacchetto Allenamento+Home, Nicola 2026-12-24 17:36):
 * (a) LED CORPO a tre bande (verde oggi, giallo 1-7 giorni, rosso >7);
 * (b) BMR calcolato dall'app (Mifflin-St Jeor) da peso/altezza/eta'/sesso
 *     del profilo — mai da Zepp/Google; profilo incompleto = N/D onesto;
 * (c) dispendio fino a ora (BMR pro-rata + attive reali) e presunto
 *     fine giornata (BMR 24h + attive) nella sezione DIARIO DI OGGI;
 * (d) ordine sezioni: DIARIO DI OGGI, ATTIVITA', CORPO, SALUTE, SONNO;
 * (e) ore attive dai minuti reali; (f) profilo in EvoSettings
 *     (parse/serialize/save, mai precompilato).
 */
fun main() {
    fun snap(date: String, src: String, vararg v: Pair<String, Double>) = DaySnapshot.from(
        v.map { DailyValueRecord(it.first, date, it.second, null, src) }, date)
    fun meal(id: String, date: String, kcal: Double, p: Double, c: Double, g: Double) =
        FoodMealRecord(id, date, "lunch", "app", externalRequestId = null,
            items = listOf(FoodItemRecord("Voce", null, null, kcal, p, c, g, null, null)))

    // (a) bande LED corpo: confini giorno di calendario
    check(bodyLedBand("2026-12-24", "2026-12-24") == LedBand.GREEN) { "oggi = verde" }
    check(bodyLedBand("2026-12-23", "2026-12-24") == LedBand.YELLOW) { "ieri (1 giorno) = giallo" }
    check(bodyLedBand("2026-12-17", "2026-12-24") == LedBand.YELLOW) { "7 giorni = giallo (confine incluso)" }
    check(bodyLedBand("2026-12-16", "2026-12-24") == LedBand.RED) { "8 giorni = rosso" }
    check(bodyLedBand(null, "2026-12-24") == LedBand.RED) { "mai arrivato = rosso" }
    check(bodyLedBand("data-rotta", "2026-12-24") == LedBand.RED) { "data illeggibile = rosso, mai crash" }

    // (b) Mifflin-St Jeor: uomo 89kg, 179cm, 39 anni = 890+1118,75-195+5 = 1818,75
    val bmr = mifflinStJeorBmr(89.0, 179, 39, "M")
    check(bmr != null && kotlin.math.abs(bmr - 1818.75) < 0.01) { "BMR uomo calcolato: $bmr" }
    val bmrF = mifflinStJeorBmr(89.0, 179, 39, "F")
    check(bmrF != null && kotlin.math.abs(bmrF - 1652.75) < 0.01) { "BMR donna calcolato: $bmrF" }
    check(mifflinStJeorBmr(89.0, null, 39, "M") == null) { "senza altezza: BMR non inventato" }
    check(mifflinStJeorBmr(89.0, 179, null, "M") == null) { "senza eta': BMR non inventato" }
    check(mifflinStJeorBmr(89.0, 179, 39, null) == null) { "senza sesso: BMR non inventato" }
    check(mifflinStJeorBmr(null, 179, 39, "M") == null) { "senza peso: BMR non inventato" }
    check(ageYearsAt(1987, "2026-12-24") == 39) { "eta' per anno dal profilo" }

    // (c) bilancio: a mezzogiorno (720 min) pro-rata = BMR/2; attive 800
    val bal = computeEnergyBalance(89.0, 179, 1987, "M", "2026-12-24", 720, 800.0)
    check(bal != null && kotlin.math.abs(bal.soFarKcal - (1818.75 / 2 + 800.0)) < 0.01) { "fino a ora = pro-rata + attive: $bal" }
    check(bal != null && kotlin.math.abs(bal.projectedKcal - (1818.75 + 800.0)) < 0.01) { "presunto fine giornata = BMR 24h + attive: $bal" }
    check(computeEnergyBalance(89.0, 179, 1987, "M", "2026-12-24", 720, null) == null) {
        "senza calorie attive reali: dispendio non dichiarato" }

    // (f) profilo: altezza precompilata 169 (confermata da Nicola, lotto 550),
    // anno/sesso mai precompilati, round-trip, salvataggio
    check(EvoSettings().heightCm == 169 && EvoSettings().birthYear == null && EvoSettings().sex == null) {
        "default: altezza 169 confermata, anno/sesso non precompilati" }
    val prof = EvoSettings(heightCm = 179, birthYear = 1987, sex = "M")
    check(parseSettings(serializeSettings(prof)) == prof) { "round-trip profilo in serialize/parse" }
    check(parseSettings(serializeSettings(EvoSettings())) == EvoSettings()) { "round-trip default invariato" }
    val store = object : SettingsStore {
        var raw: String? = null
        override fun readRaw(): String? = raw
        override fun writeRaw(raw: String) { this.raw = raw }
    }
    val (okSave, _) = saveProfile(store, "179", "1987", "M")
    check(okSave && parseSettings(store.raw).heightCm == 179) { "saveProfile persiste l'altezza" }
    val (okBad, _) = saveProfile(store, "999", "1987", "M")
    check(!okBad && parseSettings(store.raw).heightCm == 179) { "altezza fuori range: rifiutata, nulla scritto" }
    val (okGoals, _) = saveSettings(store, "12000", "4", "")
    check(okGoals && parseSettings(store.raw).heightCm == 179) { "saveSettings conserva il profilo" }

    // (d)+(c)+(e) integrazione dashboard
    val todayIso = "2026-12-24"
    val d20 = snap("2026-12-20", "zepp", "fat_percent" to 32.0)
    val d23 = snap("2026-12-23", "zepp", "weight_kg" to 89.0, "bmr_kcal" to 1741.0)
    val d24 = snap(todayIso, "health_connect",
        "steps" to 20000.0, "active_calories_kcal" to 800.0,
        "cardio_training_min" to 50.0, "strength_training_min" to 46.0)
    val diary = DayDiary(todayIso, listOf(meal("m", todayIso, 1240.0, 92.0, 118.0, 41.0)))
    val dash = buildDashboard(listOf(d20, d23, d24), todayIso, diary, 2700.0,
        heightCm = 169, birthYear = 1987, sex = "M", nowMinutesOfDay = 720)
    check(dash.sections.map { it.title } == listOf("DIARIO DI OGGI", "ATTIVITÀ", "CORPO", "SALUTE", "SONNO")) {
        "ordine sezioni del pacchetto: ${dash.sections.map { it.title }}" }
    val diario = dash.sections[0]
    check(diario.rows[1].label == "Dispendio fino a ora" && diario.rows[1].valueText == "1.678 kcal") {
        "dispendio fino a ora in Home (BMR/2 878 + attive 800): ${diario.rows[1]}" }
    check(diario.rows[2].label == "Dispendio presunto fine giornata" && diario.rows[2].valueText == "2.556 kcal") {
        "dispendio presunto (BMR 1756 + attive 800): ${diario.rows[2]}" }
    val corpo = dash.sections[2]
    val bmrRow = corpo.rows.first { it.label.startsWith("Metabolismo basale") }
    check(bmrRow.label == "Metabolismo basale (calcolato)" && bmrRow.valueText == "1.756 kcal") {
        "in CORPO il BMR e' quello CALCOLATO (1756, con 169 cm confermati), non quello Zepp (1741): $bmrRow" }
    check(corpo.big[0].ledBand == LedBand.YELLOW) { "peso di ieri: LED giallo (1 giorno): ${corpo.big[0]}" }
    check(corpo.big[1].ledBand == LedBand.YELLOW && corpo.big[1].valueText == "32,0 %") {
        "grasso: ultima rilevazione per-metrica (20/12, 4 giorni) con LED giallo: ${corpo.big[1]}" }
    val att = dash.sections[1]
    check(att.rows.any { it.label == "Ore attive" && it.valueText == "1h36" }) { "ore attive dai minuti reali: ${att.rows}" }

    // Profilo incompleto: dispendio N/D onesto, BMR resta quello della bilancia in CORPO
    val dashNoProfile = buildDashboard(listOf(d20, d23, d24), todayIso, diary, 2700.0, nowMinutesOfDay = 720)
    check(dashNoProfile.sections[0].rows[1].valueText == "N/D") {
        "senza profilo: dispendio N/D, mai inventato: ${dashNoProfile.sections[0].rows[1]}" }
    check(dashNoProfile.sections[2].rows.first { it.label.startsWith("Metabolismo") }.valueText == "1.741 kcal") {
        "senza profilo: in CORPO resta il BMR della bilancia come misura della bilancia" }

    println("HomeEnergy493Check OK: LED corpo a 3 bande con confini di calendario, BMR Mifflin-St Jeor calcolato (non Zepp), dispendio fino-a-ora/presunto da attive reali, ordine sezioni pacchetto, ore attive, profilo EvoSettings con sola altezza 169 precompilata (confermata da Nicola)")
}
