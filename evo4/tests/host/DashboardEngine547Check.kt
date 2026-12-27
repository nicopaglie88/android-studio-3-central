import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.home.*

/**
 * Lotto 547 (dettatura Nicola 2026-12-25 09:08): la Home usa il
 * motore in tempo reale — (a) ATTIVITA': «Kcal consumate» = BMR
 * pro-rata + attive e riga «Kcal presunte fine giornata»; il totale
 * server NON e' piu' la kcal in vista col motore attivo (resta
 * riscontro in Evoluzione); (b) DIARIO: obiettivo AUTOMATICO =
 * presunto fine giornata e nota «Delta: presunto - assunte»;
 * (c) senza motore (profilo incompleto): comportamento precedente
 * onesto — «Kcal totali» server e obiettivo dal fabbisogno passato;
 * (d) CORPO: riga riscontro Katch solo con BIA reale.
 */
fun main() {
    fun snap(date: String, src: String, vararg v: Pair<String, Double>) = DaySnapshot.from(
        v.map { DailyValueRecord(it.first, date, it.second, null, src) }, date)
    fun meal(id: String, date: String, kcal: Double, p: Double, c: Double, g: Double) =
        FoodMealRecord(id, date, "lunch", "app", externalRequestId = null,
            items = listOf(FoodItemRecord("Voce", null, null, kcal, p, c, g, null, null)))

    val todayIso = "2026-12-25"
    // Peso+grasso ieri (BIA reale), oggi passi/attive/totali server.
    // BMR Mifflin (89 kg, 169 cm confermati da Nicola, 39 anni) = 1756,25;
    // a mezzogiorno consumate = 878,125 + 800 = 1678,125 -> 1.678;
    // presunte = 2556,25 -> 2.556.
    // Katch (grasso 31,7%) = 1683,0 -> 1.683.
    val d24 = snap("2026-12-24", "zepp", "weight_kg" to 89.0, "fat_percent" to 31.7)
    val d25 = snap(todayIso, "health_connect",
        "steps" to 20000.0, "distance_km" to 14.0, "active_calories_kcal" to 800.0,
        "total_calories_kcal" to 3637.0)
    val diary = DayDiary(todayIso, listOf(meal("m", todayIso, 1240.0, 92.0, 118.0, 41.0)))
    val dash = buildDashboard(listOf(d24, d25), todayIso, diary, 2700.0,
        heightCm = 169, birthYear = 1987, sex = "M", nowMinutesOfDay = 720)

    val att = dash.sections.first { it.title == "ATTIVITÀ" }
    val consumate = att.big.first { it.label == "Kcal consumate" }
    check(consumate.valueText == "1.678" && consumate.fresh == FreshKind.FRESH) {
        "kcal consumate dal motore (pro-rata+attive), LED dal record attive: $consumate" }
    check(att.big.none { it.label == "Kcal totali" }) { "col motore il totale server non e' la kcal in vista: ${att.big}" }
    val presunte = att.rows.first { it.label == "Kcal presunte fine giornata" }
    check(presunte.valueText == "2.556") { "kcal presunte in Attivita': $presunte" }

    val diario = dash.sections.first { it.title == "DIARIO DI OGGI" }
    check(diario.rows[0].valueText == "1.240 / 2.556 kcal") {
        "obiettivo automatico = presunto (2.556), non il fabbisogno passato (2.700): ${diario.rows[0]}" }
    check(diario.note == "Delta: +1.316 kcal") { "delta = presunto - assunte, segno esplicito (lotto 804, E68/V4-02): ${diario.note}" }
    check(diario.progress != null && kotlin.math.abs(diario.progress!! - 1240f / 2556.25f) < 0.001f) {
        "barra sul presunto: ${diario.progress}" }

    val corpo = dash.sections.first { it.title == "CORPO" }
    val katchRow = corpo.rows.first { it.label == "BMR Katch (riscontro)" }
    check(katchRow.valueText == "1.683 kcal") { "riscontro Katch in CORPO da BIA reale: $katchRow" }

    // (c) senza profilo: nessun motore, fallback onesto precedente.
    val dashNoEngine = buildDashboard(listOf(d24, d25), todayIso, diary, 2700.0, nowMinutesOfDay = 720)
    val att2 = dashNoEngine.sections.first { it.title == "ATTIVITÀ" }
    check(att2.big.first { it.label == "Kcal totali" }.valueText == "3.637") {
        "senza motore: kcal totali server come prima: ${att2.big}" }
    check(att2.rows.none { it.label == "Kcal presunte fine giornata" }) { "senza motore: niente presunte inventate" }
    val diario2 = dashNoEngine.sections.first { it.title == "DIARIO DI OGGI" }
    check(diario2.rows[0].valueText == "1.240 / 2.700 kcal" && diario2.note == "Residuo: 1.460 kcal") {
        "senza motore: obiettivo/residuo dal fabbisogno passato: ${diario2.rows[0]} ${diario2.note}" }
    check(dashNoEngine.sections.first { it.title == "CORPO" }.rows.none { it.label.contains("Katch") }) {
        "senza motore: niente riga Katch" }

    println("DashboardEngine547Check OK: Attivita' dal motore (consumate/presunte, totale server fuori vista), Diario con obiettivo automatico=presunto e Delta, CORPO con riscontro Katch, fallback onesto senza motore")
}
