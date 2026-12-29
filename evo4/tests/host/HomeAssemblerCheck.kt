import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.home.*
import it.evoluzione.evo4.ui.impostazioni.EvoSettings

/**
 * Verifica host dell'assemblatore Home (aggancio Home <-> repository, passo 2026-12-19).
 * Fixture ancorata ai dati REALI 2026-12-18 già verificati nei run precedenti
 * (passi 24110, cardio 179, sonno 370, peso 82,4); il fabbisogno 2270 e il pasto
 * da 1850 kcal sono la stessa fixture di HomeCheck, per attesa delta +420 (segno unico lotto 788).
 */
fun main() {
    fun snap(date: String, vararg v: Pair<String, Double>) = DaySnapshot.from(
        v.map { DailyValueRecord(it.first, date, it.second, null, "health_connect") }, date)
    fun meal(id: String, date: String, kcal: Double) = FoodMealRecord(id, date, "lunch", "app",
        externalRequestId = null, items = listOf(FoodItemRecord("Voce", null, null, kcal, 0.0, 0.0, 0.0, null, null)))

    val today = snap("2026-12-18",
        "steps" to 24110.0, "cardio_training_min" to 179.0, "strength_training_min" to 51.0,
        "sleep_duration_min" to 370.0, "weight_kg" to 82.4, "total_calories_kcal" to 2270.0)
    val d16 = snap("2026-12-16", "cardio_training_min" to 60.0, "total_calories_kcal" to 2100.0)
    val d17 = snap("2026-12-17", "total_calories_kcal" to 2200.0) // fabbisogno ma NESSUN pasto: escluso dai delta
    val week = listOf(d16, d17, today)
    val diaries = mapOf(
        "2026-12-16" to DayDiary("2026-12-16", listOf(meal("a", "2026-12-16", 1800.0))),
        "2026-12-17" to DayDiary("2026-12-17", emptyList()),
        "2026-12-18" to DayDiary("2026-12-18", listOf(meal("b", "2026-12-18", 1850.0))),
    )
    val weights = listOf("2026-12-11" to 83.0, "2026-12-14" to 82.9, "2026-12-18" to 82.4)
    // Lotto 697 (E45): profilo esplicito per il presunto del motore nei
    // delta settimanali; con sole totali presenti il presunto da ripiego
    // a giorno intero coincide col totale -> delta attesi invariati.
    val st = assembleHome(HomeWeekInput(today, diaries.getValue("2026-12-18"), week, diaries, weights,
        hasAnyPlan = true, inProgressWorkout = null,
        settings = EvoSettings(heightCm = 169, birthYear = 1988, sex = "M"),
        sync = SyncStripState(SyncKind.NOT_CONNECTED, "○ Sync non collegata · dati locali sul telefono")))

    val bal = st.balance as BalanceState.Ready
    check(bal.deltaKcal == 420.0 && bal.label == "deficit") { "fabbisogno = presunto motore (riplego a giorno intero = totale 2270 in questa fixture): $bal" }

    // Lotto 699 (E45 residuo b): caso DISCRIMINANTE — attive reali
    // presenti: il fabbisogno e' BMR Mifflin + attive (1.695,25 + 300
    // = 1.995,25 per 82,4 kg/169 cm/38 anni), NON il totale 2270.
    val todayAct = snap("2026-12-18",
        "steps" to 24110.0, "weight_kg" to 82.4, "total_calories_kcal" to 2270.0,
        "active_calories_kcal" to 300.0)
    val stAct = assembleHome(HomeWeekInput(todayAct, diaries.getValue("2026-12-18"), week, diaries, weights,
        hasAnyPlan = true, inProgressWorkout = null,
        settings = EvoSettings(heightCm = 169, birthYear = 1988, sex = "M"),
        sync = SyncStripState(SyncKind.NOT_CONNECTED, "x")))
    val balAct = stAct.balance as BalanceState.Ready
    check(balAct.requirementKcal == 1995.25 && balAct.deltaKcal == 145.25) {
        "fabbisogno motore con attive reali (1995,25, non il totale 2270): $balAct" }
    check(stAct.goalBar!!.kcal.target == 1995.25) { "barra obiettivo sul presunto motore: ${stAct.goalBar}" }

    // Lotto 699: giorno SELEZIONATO — obiettivo Dashboard = presunto
    // motore a giorno intero sullo snapshot del giorno (BMR su 82,9 kg
    // = 1.700,25 + attive 100 = 1.800,25), NON il suo totale 2100.
    val selAct = snap("2026-12-16", "cardio_training_min" to 60.0, "total_calories_kcal" to 2100.0,
        "active_calories_kcal" to 100.0)
    val stSel = assembleHome(HomeWeekInput(today, diaries.getValue("2026-12-18"), week, diaries, weights,
        hasAnyPlan = true, inProgressWorkout = null,
        settings = EvoSettings(heightCm = 169, birthYear = 1988, sex = "M"),
        sync = SyncStripState(SyncKind.NOT_CONNECTED, "x"),
        selectedIso = "2026-12-16", selectedSnapshot = selAct,
        selectedDiary = diaries.getValue("2026-12-16")))
    val selGoalRow = stSel.dashboard!!.sections.first { it.title.startsWith("DIARIO") }
        .rows.first { it.label == "Assunte / Consumo presunto" }
    check(selGoalRow.valueText.contains("1.800")) { "obiettivo giorno selezionato = presunto motore 1.800, non totale 2100: ${selGoalRow.valueText}" }
    val steps = st.steps as StepsState.Ready
    check(steps.total == 24110.0 && steps.sourceLabel == "Health Connect" && steps.sourceTime == null) { "fonte passi onesta: $steps" }
    val trend = st.trend as TrendState.Ready
    check(trend.summary.contains("delta medio +360 kcal") && trend.summary.contains("2/7 allenamenti")) {
        "trend: delta solo giorni con pasti+presunto motore (+300, +420), workout 2 giorni: ${trend.summary}" }
    val body = st.body as BodyState.Ready
    check(body.weightKg == 82.4 && !body.stale && body.weightDateLabel == "2026-12-18") { "corpo oggi: $body" }
    check(st.hero.kind == HeroKind.REST) { "hero senza azioni dovute: ${st.hero}" }

    // P1-17 (passo 112): barra obiettivo integrata in Home — kcal dal
    // fabbisogno dichiarato 2270, proteine NON calcolabili perche'
    // EvoSettings non ha un obiettivo proteine (nessun default).
    val gb = st.goalBar!!
    check(gb.kcal.calculable && gb.kcal.consumed == 1850.0 && gb.kcal.target == 2270.0 && gb.kcal.residual == 420.0 && gb.kcal.percent == 81) { "barra kcal da fabbisogno dichiarato: ${gb.kcal}" }
    check(!gb.protein.calculable && gb.protein.reason!!.contains("non impostato") && gb.protein.consumed == null) { "barra proteine senza fonte dichiarata: ${gb.protein}" }
    check(!gb.bothCalculable && gb.statusText.contains("Una sola barra")) { "stato barra onesto: ${gb.statusText}" }
    check(gb.residualLine.contains("mancano 420 kcal") && !gb.residualLine.contains("Proteine")) { "residuo Home solo parte calcolabile: ${gb.residualLine}" }

    // Pesata vecchia (fuori settimana): card Corpo la mostra stale, hero chiede la pesata (>3g)
    val stOld = assembleHome(HomeWeekInput(today.copy(values = today.values - "weight_kg"),
        diaries.getValue("2026-12-18"), week, diaries,
        listOf("2026-12-11" to 83.0, "2026-12-13" to 82.9),
        hasAnyPlan = true, inProgressWorkout = null,
        settings = EvoSettings(heightCm = 169, birthYear = 1988, sex = "M"),
        sync = SyncStripState(SyncKind.NOT_CONNECTED, "x")))
    val bodyOld = stOld.body as BodyState.Ready
    check(bodyOld.weightKg == 82.9 && bodyOld.stale) { "pesata fuori settimana stale: $bodyOld" }
    check(stOld.hero.kind == HeroKind.MISSING_WEIGHT) { "hero pesata 5 giorni fa: ${stOld.hero}" }
    check(stOld.trend is TrendState.Ready) { "trend resta dai delta anche senza pesate in settimana: ${stOld.trend}" }

    // Seduta in corso batte tutto (precedenza SPEC §2.2), nessuna scheda -> crea scheda
    val stActive = assembleHome(HomeWeekInput(today, diaries.getValue("2026-12-18"), week, diaries, weights,
        hasAnyPlan = true, inProgressWorkout = "Scheda A · Giorno 1",
        sync = SyncStripState(SyncKind.NOT_CONNECTED, "x")))
    check(stActive.hero.kind == HeroKind.RESUME_WORKOUT) { "hero seduta in corso: ${stActive.hero}" }
    val stNoPlan = assembleHome(HomeWeekInput(today, diaries.getValue("2026-12-18"), week, diaries, weights,
        hasAnyPlan = false, inProgressWorkout = null,
        sync = SyncStripState(SyncKind.NOT_CONNECTED, "x")))
    check(stNoPlan.hero.kind == HeroKind.CREATE_FIRST_PLAN) { "hero nessuna scheda: ${stNoPlan.hero}" }

    // Vuoto totale: stati onesti, nessun numero inventato
    val emptySnap = DaySnapshot("2026-12-19", emptyMap())
    val stEmpty = assembleHome(HomeWeekInput(emptySnap, DayDiary("2026-12-19", emptyList()),
        listOf(emptySnap), emptyMap(), emptyList(), hasAnyPlan = false, inProgressWorkout = null,
        sync = SyncStripState(SyncKind.NOT_CONNECTED, "○ Fonti non collegate · Tocca per collegare")))
    check(stEmpty.balance is BalanceState.Empty && stEmpty.steps is StepsState.NoSource && stEmpty.body is BodyState.NoWeight) { "vuoto onesto: $stEmpty" }
    val gbEmpty = stEmpty.goalBar!!
    check(!gbEmpty.kcal.calculable && !gbEmpty.protein.calculable && gbEmpty.residualLine.contains("non calcolabile")) { "barra obiettivo vuota onesta, nessun default: $gbEmpty" }

    println("HomeAssemblerCheck OK: fabbisogno di oggi = presunto motore (lotto 699, E45: ripiego = totale 2270, delta +420; con attive reali = 1.995,25, non il totale; giorno selezionato = 1.800,25, non 2100), fonte passi Health Connect senza ora inventata, trend delta medio +360 su soli giorni con pasti+presunto motore (lotto 697, E45), 2/7 allenamenti, pesata fuori settimana stale + hero pesata mancante, precedenza seduta in corso, vuoto onesto, barra obiettivo P1-17 in Home con kcal dal fabbisogno dichiarato e proteine non calcolabili senza fonte dichiarata")
}
