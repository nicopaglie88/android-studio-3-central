import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.home.*

fun main() {
    // Dati REALI 2026-12-18 (sola lettura backend, verificati nei run precedenti)
    val snap = DaySnapshot.from(listOf(
        DailyValueRecord("steps", "2026-12-18", 24110.0, "count", "health_connect"),
        DailyValueRecord("cardio_training_min", "2026-12-18", 179.0, "min", "health_connect"),
        DailyValueRecord("sleep_duration_min", "2026-12-18", 370.0, "min", "health_connect"),
        DailyValueRecord("weight_kg", "2026-12-18", 82.4, "kg", "health_connect"),
    ), "2026-12-18")
    val diary = DayDiary("2026-12-18", listOf(FoodMealRecord("m1", "2026-12-18", "lunch", "app", externalRequestId = "r1",
        items = listOf(FoodItemRecord("Pasto reale-like", null, null, 1850.0, 142.0, 180.0, 58.0, null, null)))))
    val st = buildHome(snap, diary, SyncStripState(SyncKind.OK, "● Sincronizzato 09:41 · Zepp ✓ · Health ✓ · OTA ✓"),
        NextActionInput(todayWorkout = "Allenamento petto/tricipiti", todayWorkoutMeta = "Scheda A · ~55 min · ultimo: 16 dic"),
        requirementKcal = 2270.0, stepsSourceLabel = "Health Connect", stepsSourceTime = "09:38",
        weightHistory = listOf("2026-12-11" to 83.0, "2026-12-18" to 82.4), weightDateLabel = "18 dic",
        weekDeltas = listOf(-400.0, -360.0), weekWorkouts = 4)
    val bal = st.balance as BalanceState.Ready
    check(bal.deltaKcal == 420.0 && bal.isDeficit && bal.label == "deficit") { "delta segno unico: $bal" }
    check(fmtSignedKcal(-420.0) == "−420 kcal" && fmtIntIT(12480.0) == "12.480" && fmtDecIT(82.4) == "82,4") { "formattazione IT" }
    val steps = st.steps as StepsState.Ready
    check(steps.total == 24110.0 && steps.cardioSteps == null) { "split passi non inventato: $steps" }
    val body = st.body as BodyState.Ready
    check(body.sleepLabel == "Sonno 6h10" && body.weightKg == 82.4) { "corpo: $body" }
    check(st.hero.kind == HeroKind.TODAY_WORKOUT && st.diary.mealCount == 1) { "hero/diario: ${st.hero} ${st.diary}" }

    // Stati onesti: vuoto, zero != N/D, fabbisogno mancante
    val empty = buildHome(DaySnapshot("2026-12-19", emptyMap()), DayDiary("2026-12-19", emptyList()),
        SyncStripState(SyncKind.NOT_CONNECTED, "○ Fonti non collegate · Tocca per collegare"),
        NextActionInput(hasAnyPlan = false), requirementKcal = null)
    check(empty.balance is BalanceState.Empty && empty.steps is StepsState.NoSource && empty.body is BodyState.NoWeight) { "stati vuoti: $empty" }
    check(empty.hero.kind == HeroKind.CREATE_FIRST_PLAN) { "hero vuoto: ${empty.hero}" }
    val zeroSteps = buildHome(DaySnapshot.from(listOf(DailyValueRecord("steps", "2026-12-19", 0.0, "count", "health_connect")), "2026-12-19"),
        DayDiary("2026-12-19", emptyList()), SyncStripState(SyncKind.OK, "ok"), NextActionInput(), requirementKcal = 2000.0,
        stepsSourceLabel = "Health Connect")
    check((zeroSteps.steps as StepsState.Ready).total == 0.0) { "zero reale deve mostrarsi: ${zeroSteps.steps}" }

    // Precedenza hero: seduta in corso > oggi > pasto > pesata > riposo
    check(heroFrom(NextActionInput(inProgressWorkout = "Seduta X", todayWorkout = "Y")).kind == HeroKind.RESUME_WORKOUT)
    check(heroFrom(NextActionInput(missingMainMeal = "cena", daysSinceWeight = 9)).kind == HeroKind.MISSING_MEAL)
    check(heroFrom(NextActionInput(daysSinceWeight = 9)).kind == HeroKind.MISSING_WEIGHT)
    println("HomeCheck OK: delta +420 deficit (segno unico I-DAT-05, lotto 788) su dati reali 2026-12-18, passi 24110 senza split inventato, sonno 6h10, stati vuoti/N-D onesti, precedenza hero SPEC §2.2")
}
