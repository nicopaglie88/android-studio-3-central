import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.home.*

fun ck58(cond: Boolean, msg: String) { if (!cond) throw AssertionError("OggiPulitaE58Check: $msg") }

/**
 * E58 (lotto 786, quadro C.5 + dettaglio chat 6): (a) l'etichetta fonte in
 * facciata non e' mai il codice grezzo («google_health»); (b) il delta ha
 * SEGNO UNICO tra Oggi (nota della sezione Diario) e Dashboard (summary):
 * presunto − assunte (I-DAT-05), positivo = deficit atteso.
 */
fun main() {
    ck58(sourceLabelFor("google_health") == "Google Health", "google_health grezzo: ${sourceLabelFor("google_health")}")
    ck58(sourceLabelFor("fitbit") == "Fitbit Air", "fitbit grezzo: ${sourceLabelFor("fitbit")}")
    ck58(sourceLabelFor("health_connect") == "Health Connect", "health_connect: ${sourceLabelFor("health_connect")}")
    ck58(sourceLabelFor("zepp") == "Zepp", "zepp: ${sourceLabelFor("zepp")}")

    fun snap(date: String, src: String, vararg v: Pair<String, Double>) = DaySnapshot.from(
        v.map { DailyValueRecord(it.first, date, it.second, null, src) }, date)
    fun meal(id: String, date: String, kcal: Double) =
        FoodMealRecord(id, date, "lunch", "app", externalRequestId = null,
            items = listOf(FoodItemRecord("Voce", null, null, kcal, 10.0, 10.0, 5.0, null, null)))
    val todayIso = "2026-12-25"
    val d24 = snap("2026-12-24", "zepp", "weight_kg" to 89.0, "fat_percent" to 31.7)
    val d25 = snap(todayIso, "google_health",
        "steps" to 20000.0, "active_calories_kcal" to 800.0, "total_calories_kcal" to 3637.0)
    val diary = DayDiary(todayIso, listOf(meal("m", todayIso, 1240.0)))
    val dash = buildDashboard(listOf(d24, d25), todayIso, diary, 2700.0,
        heightCm = 169, birthYear = 1987, sex = "M", nowMinutesOfDay = 720)
    // Presunto motore = 2.556,25 (BMR 1.756,25 + attive 800): delta unico
    // = 2.556,25 − 1.240 = +1.316,25 su ENTRAMBE le superfici.
    val diario = dash.sections.first { it.title == "DIARIO DI OGGI" }
    ck58(diario.note == "Delta: +1.316 kcal", "nota Oggi (segno esplicito dal lotto 804): ${diario.note}")
    val delta = dash.summary?.deltaKcal
    ck58(delta != null && kotlin.math.abs(delta - 1316.25) < 0.01, "summary delta segno unico: $delta")
    ck58(DashboardLogic.deltaTag(delta) == "DEFICIT ATTESO", "tag su delta positivo: ${DashboardLogic.deltaTag(delta)}")
    ck58(DashboardLogic.deltaTag(-100.0) == "SURPLUS ATTESO", "tag su delta negativo")
    ck58(DashboardLogic.deltaTag(0.0) == "IN PARI", "tag zero")
    // Fonte passi google_health: etichetta umana in sezione ATTIVITA'.
    val att = dash.sections.first { it.title == "ATTIVITÀ" }
    ck58(att.sourceLabel == "Google Health", "fonte attivita': ${att.sourceLabel}")
    println("OggiPulitaE58Check OK: fonte mai grezza, delta segno unico presunto-assunte")
}
