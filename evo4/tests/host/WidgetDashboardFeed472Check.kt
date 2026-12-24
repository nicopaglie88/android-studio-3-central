import it.evoluzione.evo4.ui.home.*
import it.evoluzione.evo4.ui.widget.*
import it.evoluzione.evo4.data.model.*

fun snap(date: String, vararg v: Pair<String, Double>) = DaySnapshot.from(
    v.map { DailyValueRecord(it.first, date, it.second, null, "fitbit") }, date)

fun diary() = DayDiary("2026-12-24", emptyList())

fun main() {
    // parse interi IT
    check(parseDashboardIntIT("21.300") == 21300L)
    check(parseDashboardIntIT("950") == 950L)
    check(parseDashboardIntIT("N/D") == null)
    check(parseDashboardIntIT("abc") == null)
    check(parseDashboardIntIT("") == null)

    val today = "2026-12-24"
    // oggi, passi freschi -> alimentati
    val dash = buildDashboard(listOf(snap(today, "steps" to 21300.0)), today, diary(), null)
    val r = widgetDataFromDashboard(dash)
    check(r.data.totalSteps == 21300L) { "passi attesi 21300: ${r.data}" }
    check(r.fedFields.contains("passi"))
    check(r.data.stepsSource?.isNotBlank() == true)
    check(r.rejectedCount == 0)

    // passi fermi (ieri) -> LED rosso -> NON alimentati, dichiarato
    val stale = buildDashboard(listOf(snap("2026-12-23", "steps" to 10000.0)), today, diary(), null)
    val r2 = widgetDataFromDashboard(stale)
    check(r2.data.totalSteps == null) { "passi fermi non devono alimentare: ${r2.data}" }
    check(r2.statusText.contains("fermo"))

    // nessun dato -> NON alimentati
    val empty = buildDashboard(emptyList(), today, diary(), null)
    check(widgetDataFromDashboard(empty).data.totalSteps == null)

    // altro giorno selezionato -> mai alimentato
    val other = buildDashboard(listOf(snap("2026-12-23", "steps" to 5000.0)), today, diary(), null, selectedIso = "2026-12-23")
    val r4 = widgetDataFromDashboard(other)
    check(r4.data.totalSteps == null && r4.statusText.contains("altro giorno")) { r4.statusText }

    // split coerente -> alimentato; incoerente -> rifiutato conteggiato
    val ok = buildDashboard(listOf(snap(today, "steps" to 10000.0)), today, diary(), null, stepsSplit = 3000.0 to 7000.0)
    val r5 = widgetDataFromDashboard(ok)
    check(r5.data.cardioSteps == 3000L && r5.data.dailySteps == 7000L) { "split: ${r5.data}" }
    val bad = buildDashboard(listOf(snap(today, "steps" to 10000.0)), today, diary(), null, stepsSplit = 3000.0 to 6000.0)
    val r6 = widgetDataFromDashboard(bad)
    check(r6.data.totalSteps == 10000L && r6.data.cardioSteps == null && r6.rejectedCount == 1) { "split incoerente: ${r6.data} rej=${r6.rejectedCount}" }

    println("WidgetDashboardFeed472Check OK")
}
