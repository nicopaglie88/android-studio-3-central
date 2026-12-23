import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.home.*
import it.evoluzione.evo4.ui.widget.*
import java.time.LocalDate

/**
 * Verifica host passo 397 (fronte 3): verdetto dell'analisi del mattino
 * sul widget — alimentato SOLO da un'analisi reale con verdetto
 * calcolato; dati insufficienti/analisi assente = NON alimentato
 * dichiarato; riga render onesta; persistenza a 9 campi con lettura
 * delle righe storiche a 8 campi (mattino NON dichiarato).
 */
fun main() {
    fun snap(date: String, vararg v: Pair<String, Double>) = DaySnapshot.from(
        v.map { DailyValueRecord(it.first, date, it.second, null, "health_connect") }, date)
    fun meal(id: String, date: String, kcal: Double) = FoodMealRecord(id, date, "lunch", "app",
        externalRequestId = null, items = listOf(FoodItemRecord("Voce", null, null, kcal, 0.0, 0.0, 0.0, null, null)))

    val todayIso = "2026-12-22"
    val todayDate = LocalDate.parse(todayIso)
    val snaps = ArrayList<DaySnapshot>()
    val diaries = HashMap<String, DayDiary>()
    for (back in 34 downTo 1) {
        val d = todayDate.minusDays(back.toLong()).toString()
        snaps.add(snap(d, "resting_hr_bpm" to 60.0, "hrv_ms" to 50.0, "sleep_duration_min" to 420.0,
            "cardio_training_min" to 60.0, "total_calories_kcal" to 2500.0))
        diaries[d] = DayDiary(d, listOf(meal("m$back", d, 2300.0)))
    }
    snaps.add(snap(todayIso, "resting_hr_bpm" to 60.0, "hrv_ms" to 50.0, "sleep_duration_min" to 420.0))
    diaries[todayIso] = DayDiary(todayIso, emptyList())
    val pronto = buildMorningAnalysis(snaps, diaries, todayIso)
    check(pronto.verdict == MorningVerdict.PRONTO) { "fixture: atteso PRONTO, ottenuto ${pronto.verdict}" }
    val insufficiente = buildMorningAnalysis(snaps.take(3), diaries, todayIso)
    check(insufficiente.verdict == MorningVerdict.DATI_INSUFFICIENTI) { "fixture: atteso DATI_INSUFFICIENTI, ottenuto ${insufficiente.verdict}" }

    fun home(morning: MorningAnalysisState?) = buildHome(
        today = snap(todayIso, "steps" to 12000.0),
        diary = DayDiary(todayIso, listOf(meal("t1", todayIso, 2150.0))),
        sync = SyncStripState(SyncKind.OK, "ok"),
        nextAction = NextActionInput(todayWorkout = "Allenamento A"),
        requirementKcal = 2500.0, stepsSplit = 4000.0 to 8000.0,
        stepsSourceLabel = "Health Connect", stepsSourceTime = "alle 12:30",
    ).copy(morning = morning)

    // 1) Verdetto reale calcolato: alimentato, in fedFields e nei dati.
    val fed = widgetDataFromHome(home(pronto))
    check(fed.data.morningVerdictLabel == "Pronto" && fed.fedFields.contains("mattino")) {
        "verdetto PRONTO alimentato sul widget: ${fed.statusText}" }
    check(fed.statusText.contains("/4")) { "conteggio campi aggiornato a 4: ${fed.statusText}" }

    // 2) Dati insufficienti o analisi assente: NON alimentato dichiarato.
    val notFed = widgetDataFromHome(home(insufficiente))
    check(notFed.data.morningVerdictLabel == null && !notFed.fedFields.contains("mattino") &&
        notFed.statusText.contains("mattino NON alimentato")) {
        "dati insufficienti: mattino NON alimentato dichiarato: ${notFed.statusText}" }
    val absent = widgetDataFromHome(home(null))
    check(absent.data.morningVerdictLabel == null && absent.statusText.contains("mattino NON alimentato")) {
        "analisi assente: mattino NON alimentato dichiarato: ${absent.statusText}" }

    // 3) Riga render e stato scorciatoie onesti.
    val lines = widgetRenderLines(fed.data, WidgetShortcutRoutes)
    check(lines.morningLine == "Mattino: Pronto") { "riga mattino dal verdetto reale: ${lines.morningLine}" }
    val emptyLines = widgetRenderLines(DeclaredWidgetData(), emptySet())
    check(emptyLines.morningLine == "Mattino: NON dichiarato, mai inventato") {
        "riga mattino vuota onesta: ${emptyLines.morningLine}" }
    check(buildWidgetShortcutsState(fed.data, WidgetShortcutRoutes).morningReady &&
        !buildWidgetShortcutsState(DeclaredWidgetData(), emptySet()).morningReady) {
        "morningReady solo con verdetto presente" }

    // 4) Persistenza: roundtrip a 9 campi esatto; riga storica a 8 campi leggibile.
    check(parseWidgetData(serializeWidgetData(fed.data)) == fed.data) { "roundtrip dati widget con mattino esatto" }
    val legacy = parseWidgetData("-350|12000|4000|8000|Health Connect|alle 12:30|Allenamento A|allenamento")
    check(legacy.totalSteps == 12000L && legacy.morningVerdictLabel == null) {
        "riga storica a 8 campi: dati letti, mattino NON dichiarato: $legacy" }

    println("WidgetMorning397Check OK")
}
