import it.evoluzione.evo4.navigation.BottomBarItem
import it.evoluzione.evo4.navigation.EvoBottomBar
import it.evoluzione.evo4.navigation.EvoDestination
import it.evoluzione.evo4.ui.home.DashboardLogic
import it.evoluzione.evo4.ui.home.buildDashboard
import it.evoluzione.evo4.data.model.DayDiary
import it.evoluzione.evo4.data.model.DaySnapshot
import it.evoluzione.evo4.data.model.DailyValueRecord
import it.evoluzione.evo4.ui.impostazioni.EvoSettings
import it.evoluzione.evo4.ui.impostazioni.parseSettings
import it.evoluzione.evo4.ui.impostazioni.serializeSettings

fun main() {
    // Barra (lotto 915, scheda n. 19 — supera l'ordine 582): Oggi ·
    // Allenamento · Diario · Dashboard, Altro separato in fondo.
    val labels = EvoBottomBar.map { item ->
        when (item) {
            is BottomBarItem.Dest -> item.destination.label
            BottomBarItem.Other -> "Altro"
            BottomBarItem.Insert -> DashboardLogic.INSERT_LABEL
        }
    }
    check(labels == listOf("Oggi", "Allenamento", "Diario", "Dashboard", "Altro")) { "ordine barra scheda 19: $labels" }
    check(EvoBottomBar[3].let { it is BottomBarItem.Dest && it.destination == EvoDestination.DASHBOARD }) { "quarta voce = Dashboard" }
    // Delta: positivo = deficit atteso (convenzione mockup 07 SUPERATA
    // dal lotto 786/E58: segno unico I-DAT-05, presunto − assunte).
    check(DashboardLogic.deltaTag(1864.0) == "DEFICIT ATTESO") { "tag deficit" }
    check(DashboardLogic.deltaTag(-120.0) == "SURPLUS ATTESO") { "tag surplus" }
    check(DashboardLogic.deltaTag(null) == "N/D") { "tag N/D" }
    check(DashboardLogic.deltaText(1864.0) == "+1.864 kcal") { "delta con segno: ${DashboardLogic.deltaText(1864.0)}" }
    // Macro: frazione limitata, obiettivo zero = nessuna barra.
    check(DashboardLogic.macroFraction(85.0, 170) == 0.5f) { "macro 50%" }
    check(DashboardLogic.macroFraction(400.0, 170) == 1f) { "macro oltre 100% limitata" }
    check(DashboardLogic.macroFraction(10.0, 0) == 0f) { "obiettivo zero" }
    check(DashboardLogic.minutesText(null) == "—") { "minuti assenti onesti" }
    check(DashboardLogic.minutesText(13.0) == "13′") { "minuti cardio" }
    // Obiettivi macro nei settaggi: default protocollo, round-trip, tolleranza.
    val def = EvoSettings()
    check(def.proteinGoalG == 170 && def.carbsGoalG == 275 && def.fatGoalG == 80) { "default macro" }
    val custom = def.copy(proteinGoalG = 180, carbsGoalG = 300, fatGoalG = 70)
    check(parseSettings(serializeSettings(custom)) == custom) { "round-trip macro" }
    check(parseSettings("proteinGoalG=9999").proteinGoalG == 170) { "macro fuori range = default" }
    // Summary dalla dashboard reale: delta = assunte - presunto.
    fun rec(code: String, v: Double) = DailyValueRecord(code, "2026-12-25", v, null, "health_connect")
    val snap = DaySnapshot("2026-12-25", mapOf(
        "steps" to rec("steps", 3232.0),
        "cardio_training_min" to rec("cardio_training_min", 13.0),
        "strength_training_min" to rec("strength_training_min", 0.0),
    ))
    val dash = buildDashboard(listOf(snap), "2026-12-25", DayDiary("2026-12-25", emptyList()),
        requirementKcal = null, proteinGoalG = 180, carbsGoalG = 300, fatGoalG = 70)
    val sum = dash.summary!!
    check(sum.cardioMin == 13.0 && sum.strengthMin == 0.0) { "minuti per tipo: $sum" }
    check(sum.proteinGoalG == 180 && sum.carbsGoalG == 300 && sum.fatGoalG == 70) { "obiettivi nel summary" }
    check(sum.intakeKcal == 0.0) { "assunte zero reali" }
    println("Dashboard582Check OK")
}
