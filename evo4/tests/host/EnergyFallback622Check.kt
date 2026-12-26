import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.home.*

/**
 * Lotti 622+623 (residuo NOV-848, verifica remota 2026-12-26 13:47):
 * permesso HC concesso e kcal totali presenti (1.607) ma dispendio
 * ancora N/D perche' il motore esigeva active_calories_kcal, che ne'
 * l'elaboratore server (nessun tipo solo-attive) ne' HC sul telefono
 * forniscono. Ripiego DICHIARATO: attive = totali − BMR pro-rata;
 * fino-a-ora = totali esatte; presunto = BMR 24h + attive ricavate.
 */
fun main() {
    // BMR uomo 89 kg, 179 cm, 39 anni = 1818,75; a 720 min pro-rata = 909,375
    val derived = derivedActiveKcalFromTotal(1818.75, 720, 1607.0)
    check(derived != null && kotlin.math.abs(derived - 697.625) < 0.01) { "attive ricavate: $derived" }
    check(derivedActiveKcalFromTotal(1818.75, 720, null) == null) { "senza totali: nessun ripiego" }
    check(derivedActiveKcalFromTotal(1818.75, 720, 500.0) == null) { "totali sotto BMR pro-rata: ripiego incoerente, non dichiarato" }

    // Percorso primario invariato: attive reali presenti -> flag false
    val primary = computeEnergyBalanceWithTotalFallback(89.0, 179, 1987, "M", "2026-12-24", 720, 800.0, 1607.0)
    check(primary != null && !primary.activeFromTotalFallback && kotlin.math.abs(primary.activeKcal - 800.0) < 0.01) {
        "attive reali vincono sulle totali: $primary" }

    // Ripiego: fino-a-ora = totali esatte; presunto = BMR + ricavate
    val fb = computeEnergyBalanceWithTotalFallback(89.0, 179, 1987, "M", "2026-12-24", 720, null, 1607.0)
    check(fb != null && fb.activeFromTotalFallback) { "ripiego dichiarato: $fb" }
    check(fb != null && kotlin.math.abs(fb.soFarKcal - 1607.0) < 0.01) { "fino a ora = totali: $fb" }
    check(fb != null && kotlin.math.abs(fb.projectedKcal - 2516.375) < 0.01) { "presunto = BMR + ricavate: $fb" }

    // Niente attive e niente totali: N/D onesto resta
    check(computeEnergyBalanceWithTotalFallback(89.0, 179, 1987, "M", "2026-12-24", 720, null, null) == null) {
        "senza attive ne' totali: dispendio non dichiarato" }
    // Profilo incompleto: il ripiego non inventa nulla
    check(computeEnergyBalanceWithTotalFallback(89.0, null, 1987, "M", "2026-12-24", 720, null, 1607.0) == null) {
        "senza altezza: nessun ripiego" }

    // Integrazione dashboard (lotto 623): snapshot con SOLO totali
    fun snap(date: String, src: String, vararg v: Pair<String, Double>) = DaySnapshot.from(
        v.map { DailyValueRecord(it.first, date, it.second, null, src) }, date)
    fun meal(id: String, date: String, kcal: Double) = FoodMealRecord(id, date, "lunch", "app",
        externalRequestId = null, items = listOf(FoodItemRecord("Voce", null, null, kcal, 10.0, 10.0, 5.0, null, null)))
    val todayIso = "2026-12-24"
    val d23 = snap("2026-12-23", "zepp", "weight_kg" to 89.0)
    val d24 = snap(todayIso, "google_health", "steps" to 6350.0, "total_calories_kcal" to 1607.0)
    val diary = DayDiary(todayIso, listOf(meal("m", todayIso, 500.0)))
    // BMR con 169 cm: 890+1056,25-195+5 = 1756,25; a 720 min pro-rata 878,125; ricavate 728,875
    val dash = buildDashboard(listOf(d23, d24), todayIso, diary, null,
        heightCm = 169, birthYear = 1987, sex = "M", nowMinutesOfDay = 720)
    val diario = dash.sections[0]
    check(diario.rows[1].label == "Dispendio fino a ora" && diario.rows[1].valueText == "1.607 kcal") {
        "dashboard col ripiego: fino a ora = totali: ${diario.rows[1]}" }
    check(diario.rows[2].valueText == "2.485 kcal") {
        "dashboard col ripiego: presunto = 1756,25+728,875: ${diario.rows[2]}" }
    check(diario.note?.contains("attive stimate dalle kcal totali") == true) {
        "ripiego dichiarato in vista nella nota Diario: ${diario.note}" }
    val att = dash.sections[1]
    check(att.big.any { it.label == "Kcal consumate" && it.valueText == "1.607" }) {
        "ATTIVITA' col ripiego mostra Kcal consumate: ${att.big}" }

    println("EnergyFallback622Check OK: ripiego dichiarato attive=totali-BMR pro-rata (fino-a-ora=totali esatte), primario invariato, incoerenti/profilo incompleto = N/D onesto, nota Diario dichiara la stima")
}
