import it.evoluzione.evo4.ui.home.*
import it.evoluzione.evo4.ui.prove.*
import java.io.File

/** Lotto 605: Dashboard armoniosa (mockup A) — gap griglia 12dp, raggi/padding uniformi, Minuti con 3 righe nominate, Sonno-Salute con 4 righe separate su una riga sola; checklist a 60 voci con NOV-883/NOV-884 NON verificate. */
fun main() {
    check(DashboardLogic.GRID_GAP_DP == 12) { "gap griglia 12dp: ${DashboardLogic.GRID_GAP_DP}" }
    check(DashboardLogic.TILE_RADIUS_DP == 18) { "raggio tessere uniforme: ${DashboardLogic.TILE_RADIUS_DP}" }
    check(DashboardLogic.MINUTES_ROW_LABELS == listOf("Cardio", "Pesi", "Ore attive")) {
        "righe minuti nominate: ${DashboardLogic.MINUTES_ROW_LABELS}"
    }
    check(DashboardLogic.activeHoursText(56.0) == "0h56") { "ore attive 56': ${DashboardLogic.activeHoursText(56.0)}" }
    check(DashboardLogic.activeHoursText(125.0) == "2h05") { "ore attive 125': ${DashboardLogic.activeHoursText(125.0)}" }
    check(DashboardLogic.activeHoursText(null) == "—") { "ore attive assenti oneste" }
    check(DashboardLogic.minutesText(56.0) == "56′") { "minuti cardio: ${DashboardLogic.minutesText(56.0)}" }
    // Sonno-Salute: QUATTRO righe separate, HRV e SpO2 mai combinate.
    val sum = DashboardSummary(
        intakeKcal = 0.0, soFarKcal = 1838.0, projectedKcal = 1997.0, deltaKcal = -1997.0,
        proteinG = 0.0, carbsG = 0.0, fatG = 0.0, proteinGoalG = 200, carbsGoalG = 150, fatGoalG = 40,
        cardioMin = 56.0, strengthMin = null, sleepText = "5h24 · FC riposo 65",
        sleepEffPct = 80.0, activeTotalMin = 56.0, restingHrBpm = 65.0, hrvMs = 64.0, spo2Pct = 97.0)
    val rows = DashboardLogic.healthRows(sum)
    check(rows.size == 4) { "quattro righe salute: ${rows.size}" }
    check(rows.map { it.first } == listOf("Sonno", "FC riposo", "HRV", "SpO2")) { "etichette separate: $rows" }
    check(rows[0].second == "5h24 · 80%") { "sonno durata+eff: ${rows[0]}" }
    check(rows[1].second == "65 bpm" && rows[2].second == "64 ms" && rows[3].second == "97%") { "valori separati: $rows" }
    check(rows.none { it.first.contains("·") }) { "nessuna etichetta combinata tipo HRV · SpO2" }
    val nd = DashboardLogic.healthRows(null)
    check(nd.size == 4 && nd.all { it.second == "N/D" }) { "assenti = N/D onesti su 4 righe: $nd" }
    // Schermata: altezze uguali (IntrinsicSize.Max + fillMaxHeight),
    // righe a una sola riga con ellissi, niente riga combinata HRV · SpO2.
    val screen = File("app/src/main/java/it/evoluzione/evo4/ui/home/DashboardScreen.kt").readText()
    check(screen.contains("IntrinsicSize.Max") && screen.contains("fillMaxHeight()")) { "altezze uguali in griglia" }
    check(screen.contains("GRID_GAP_DP") && screen.contains("TILE_RADIUS_DP")) { "gap/raggi dalle costanti" }
    check(screen.contains("MinuteRow(\"Cardio\"") && screen.contains("MinuteRow(\"Pesi\"") && screen.contains("MinuteRow(\"Ore attive\"")) {
        "tre righe minuti in schermata"
    }
    check(!screen.contains("HRV · SpO2")) { "riga combinata HRV · SpO2 rimossa" }
    check(screen.contains("healthRows(sum)") && screen.contains("TextOverflow.Ellipsis")) { "righe salute dalla logica, ellissi attiva" }
    // Checklist: 60 voci, le due nuove in coda e NON verificate.
    check(RemoteNoveltiesChecklist.size == 62) { "voci attese 60: ${RemoteNoveltiesChecklist.size}" }
    val ids = RemoteNoveltiesChecklist.map { it.itemId }
    check(ids.takeLast(4).take(2) == listOf("NOV-883-BARRA-SCOMPARSA", "NOV-884-DASHBOARD-ARMONIOSA")) { "voci 883/884 seguite dalle 885/886 del lotto 609: ${ids.takeLast(4)}" }
    val st = buildRemoteNoveltiesState(listOf("NOV-876-DASHBOARD-DINAMICA"))
    check(st.verifiedCount == 1 && st.statusText.contains("1/62")) { "nuove voci mai verificate per estensione: ${st.statusText}" }
    val allAssertions = EmulatorTestPlan.flatMap { it.assertions }
    check(allAssertions.any { it.contains("62 voci") && it.contains("NOV-883-BARRA-SCOMPARSA") }) { "piano prove a 60 voci con NOV-883" }
    check(allAssertions.any { it.contains("NOV-884-DASHBOARD-ARMONIOSA") }) { "piano prove cita NOV-884" }
    println("DashboardHarmony605Check OK")
}
