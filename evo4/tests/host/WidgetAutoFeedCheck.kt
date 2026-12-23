import it.evoluzione.evo4.data.model.DailyValueRecord
import it.evoluzione.evo4.data.model.DayDiary
import it.evoluzione.evo4.data.model.DaySnapshot
import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.data.model.FoodMealRecord
import it.evoluzione.evo4.ui.home.SyncKind
import it.evoluzione.evo4.ui.home.SyncStripState
import it.evoluzione.evo4.ui.home.buildHome
import it.evoluzione.evo4.ui.home.NextActionInput
import it.evoluzione.evo4.ui.widget.WidgetFreshnessKind
import it.evoluzione.evo4.ui.widget.WidgetShortcutRoutes
import it.evoluzione.evo4.ui.widget.parseWidgetFedAt
import it.evoluzione.evo4.ui.widget.widgetDataFromHome
import it.evoluzione.evo4.ui.widget.widgetFreshness
import it.evoluzione.evo4.ui.widget.widgetRenderLines

private fun home(
    steps: Double? = 12000.0, split: Pair<Double, Double>? = 4000.0 to 8000.0,
    requirement: Double? = 2500.0, intake: Double = 2150.0,
    workout: String? = "Allenamento A",
) = buildHome(
    today = DaySnapshot.from(
        listOfNotNull(steps?.let { DailyValueRecord("steps", "2026-12-23", it, "count", "health_connect") }),
        "2026-12-23"),
    diary = DayDiary("2026-12-23", listOf(FoodMealRecord("m1", "2026-12-23", "lunch", "app", externalRequestId = "r1",
        items = listOf(FoodItemRecord("Pasto", null, null, intake, null, null, null, null, null))))),
    sync = SyncStripState(SyncKind.OK, "ok"),
    nextAction = NextActionInput(todayWorkout = workout),
    requirementKcal = requirement, stepsSplit = split,
    stepsSourceLabel = "Health Connect", stepsSourceTime = "alle 12:30",
)

fun main() {
    val full = widgetDataFromHome(home())
    check(full.rejectedCount == 0 && full.fedFields == listOf("delta", "passi", "prossima_azione")) {
        "auto-feed completo: delta/passi/azione alimentati dai dati veri: ${full.statusText}" }
    check(full.data.deltaKcal == -350.0 && full.data.totalSteps == 12000L &&
        full.data.cardioSteps == 4000L && full.data.dailySteps == 8000L &&
        full.data.stepsSource == "Health Connect" && full.data.nextActionRoute == "allenamento") {
        "auto-feed completo: valori Home fedeli (delta segno unico, split e fonte/ora, rotta hero allenamento)" }
    val lines = widgetRenderLines(full.data, WidgetShortcutRoutes, 1_000_000L, 1_000_000L + 10 * 60_000L)
    check(lines.contentComplete && lines.freshnessLine.contains("10 min fa")) {
        "render da auto-feed: contenuti completi e freschezza fresca dichiarata: ${lines.statusText}" }

    val noBalance = widgetDataFromHome(home(requirement = null))
    check(noBalance.data.deltaKcal == null && noBalance.fedFields == listOf("passi", "prossima_azione") &&
        noBalance.statusText.contains("delta NON alimentato")) {
        "bilancio non pronto in Home: delta NON alimentato, mai inventato: ${noBalance.statusText}" }

    val frac = widgetDataFromHome(home(steps = 12000.5))
    check(frac.data.totalSteps == null && frac.rejectedCount == 1) {
        "passi frazionari dalla fonte: rifiutati conteggiati, mai arrotondati" }

    val badSplit = widgetDataFromHome(home(split = 5000.0 to 8000.0))
    check(badSplit.data.totalSteps == null && badSplit.rejectedCount == 1) {
        "split incoerente col totale: passi rifiutati conteggiati, mai corretti" }

    val noSplit = widgetDataFromHome(home(split = null))
    check(noSplit.data.totalSteps == 12000L && noSplit.data.cardioSteps == null && noSplit.rejectedCount == 0) {
        "senza split dalla fonte: passi alimentati senza split inventato" }

    val meal = widgetDataFromHome(buildHome(
        today = DaySnapshot("2026-12-23", emptyMap()),
        diary = DayDiary("2026-12-23", emptyList()),
        sync = SyncStripState(SyncKind.OK, "ok"),
        nextAction = NextActionInput(missingMainMeal = "pranzo"),
        requirementKcal = null))
    check(meal.data.nextActionRoute == "diario" && meal.data.totalSteps == null) {
        "hero pasto mancante: rotta diario dichiarata; passi assenti NON alimentati" }

    check(widgetFreshness(null, 5_000_000L).kind == WidgetFreshnessKind.NEVER_FED) { "mai alimentato dichiarato" }
    check(widgetFreshness(5_000_000L, 5_000_000L).kind == WidgetFreshnessKind.FRESH) { "appena alimentato = fresco" }
    val stale = widgetFreshness(1_000_000L, 1_000_000L + 91 * 60_000L)
    check(stale.kind == WidgetFreshnessKind.STALE && stale.ageMinutes == 91L && stale.statusText.contains("STALE")) {
        "oltre il periodo provider: STALE dichiarato con eta', mai presentato come attuale" }
    check(widgetFreshness(9_000_000L, 5_000_000L).kind == WidgetFreshnessKind.INVALID) {
        "istante nel futuro: rifiutato dichiarato" }
    check(parseWidgetFedAt("123") == 123L && parseWidgetFedAt("abc") == null && parseWidgetFedAt("-5") == null &&
        parseWidgetFedAt(null) == null) { "parse istante tollerante: corrotto = mai alimentato" }
    println("WidgetAutoFeedCheck OK: widget alimentato SOLO dagli stati pronti della Home reale (delta Ready, passi Ready interi con fonte e split coerente, hero con rotta mappata per tipo dichiarato), valori frazionari/incoerenti rifiutati conteggiati mai corretti, freschezza fresca/STALE/mai-alimentato/futura dichiarata onestamente")
}
