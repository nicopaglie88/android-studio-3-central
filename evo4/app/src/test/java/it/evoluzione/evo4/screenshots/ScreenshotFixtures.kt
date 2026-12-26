package it.evoluzione.evo4.screenshots

import it.evoluzione.evo4.ui.home.BalanceState
import it.evoluzione.evo4.ui.home.BodyState
import it.evoluzione.evo4.ui.home.DashMetric
import it.evoluzione.evo4.ui.home.DashSection
import it.evoluzione.evo4.ui.home.DashboardSummary
import it.evoluzione.evo4.ui.home.DiaryHomeState
import it.evoluzione.evo4.ui.home.FreshKind
import it.evoluzione.evo4.ui.home.HeroKind
import it.evoluzione.evo4.ui.home.HeroState
import it.evoluzione.evo4.ui.home.HomeDashboard
import it.evoluzione.evo4.ui.home.HomeState
import it.evoluzione.evo4.ui.home.StepsState
import it.evoluzione.evo4.ui.home.SyncKind
import it.evoluzione.evo4.ui.home.SyncStripState
import it.evoluzione.evo4.ui.home.TrendState
import it.evoluzione.evo4.data.model.DayDiary
import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.data.model.FoodMealRecord
import it.evoluzione.evo4.ui.diario.DiarioState
import it.evoluzione.evo4.ui.diario.buildDiario
import it.evoluzione.evo4.ui.evoluzione.EvoluzioneUiState
import it.evoluzione.evo4.ui.evoluzione.SourceRow
import it.evoluzione.evo4.data.model.ExerciseSetRecord
import it.evoluzione.evo4.data.model.PlanDayRecord
import it.evoluzione.evo4.data.model.PlanExerciseRecord
import it.evoluzione.evo4.data.model.SessionExerciseRecord
import it.evoluzione.evo4.data.model.SessionStatus
import it.evoluzione.evo4.data.model.WorkoutPlanRecord
import it.evoluzione.evo4.data.model.WorkoutSessionRecord
import it.evoluzione.evo4.ui.allenamento.AllenamentoInput
import it.evoluzione.evo4.ui.allenamento.AllenamentoState
import it.evoluzione.evo4.ui.allenamento.buildAllenamento
import it.evoluzione.evo4.ui.seduta.SedutaState
import it.evoluzione.evo4.ui.seduta.buildSeduta

/**
 * Fixture «giornata piena reale» per i test visivi Categoria A
 * (SPEC-CATEGORIA-A-TEST-VISIVI §3.3): tutti i blocchi presenti, valori
 * plausibili completi alle lunghezze massime realistiche — è lo stato
 * pieno che spinge il contenuto fuori schermo, non quello vuoto.
 * Valori coerenti con la giornata vera di Nicola del 2026-12-26.
 */
object ScreenshotFixtures {

    const val TODAY_ISO: String = "2026-12-26"

    fun fullDayHomeState(): HomeState {
        val summary = DashboardSummary(
            intakeKcal = 1240.0,
            soFarKcal = 1524.0,
            // Forma REALE misurata sul telefono il 2026-12-26 16:18
            // (verifica remota, build 902): Obiettivo automatico
            // 2.203 kcal — coi valori veri le righe del Bilancio
            // andavano a capo e la pagina sforava di ~130-160 dp.
            projectedKcal = 2203.0,
            deltaKcal = -963.0,
            // Sparkline+chip Peso PRESENTI come sul telefono vero:
            // senza, la tessera Peso della fixture era piu' bassa
            // del reale e la suite diceva «entra» a torto.
            weightSpark = it.evoluzione.evo4.ui.home.buildWeekSparkline(
                java.time.LocalDate.parse(TODAY_ISO),
                listOf(
                    "2026-12-20" to 88.9, "2026-12-21" to 88.8, "2026-12-22" to 88.9,
                    "2026-12-23" to 88.7, "2026-12-24" to 88.8, "2026-12-25" to 88.8,
                    "2026-12-26" to 88.8,
                ),
            ),
            proteinG = 96.0, carbsG = 148.0, fatG = 41.0,
            proteinGoalG = 170, carbsGoalG = 325, fatGoalG = 80,
            cardioMin = 50.0, strengthMin = 75.0,
            sleepText = "9h01 · efficienza 98%",
            sleepEffPct = 98.0,
            activeTotalMin = 125.0,
            restingHrBpm = 64.0,
            hrvMs = 76.0,
            spo2Pct = 97.0,
        )
        val sections = listOf(
            DashSection(
                title = "CORPO", sourceLabel = "Bilancia Zepp",
                big = listOf(DashMetric("Peso", "88,8 kg", FreshKind.FRESH)),
                rows = listOf(
                    DashMetric("Grasso", "22,7%", FreshKind.FRESH),
                    DashMetric("Muscolo", "57,9 kg", FreshKind.FRESH),
                ),
            ),
            DashSection(
                title = "ATTIVITÀ", sourceLabel = "Google Health",
                big = listOf(
                    DashMetric("Passi", "6.350", FreshKind.FRESH),
                    DashMetric("Distanza", "4,4 km", FreshKind.FRESH),
                ),
                rows = listOf(DashMetric("Kcal totali", "1.607 kcal", FreshKind.FRESH)),
            ),
        )
        return HomeState(
            sync = SyncStripState(SyncKind.OK, "Fonti aggiornate"),
            hero = HeroState(HeroKind.TODAY_WORKOUT, "Allenamento di oggi", "Pesi · 07:00", "▶ Inizia", "Cambia programma"),
            balance = BalanceState.Ready(-963.0, 1240.0, 2203.0, true, "Deficit", "Presunte 2.203 − assunte 1.240", 0.56f),
            steps = StepsState.Ready(6350.0, 3200.0, 3150.0, 210.0, 180.0, "Google Health", "13:47"),
            body = BodyState.Ready(88.8, "oggi", -0.4, false, "Sonno 9h01", "Bilancia Zepp"),
            diary = DiaryHomeState(3, "3 pasti registrati", "Restano 959 kcal", false),
            trend = TrendState.Insufficient(6),
            dashboard = HomeDashboard(
                sections = sections,
                selectedIso = TODAY_ISO,
                todayIso = TODAY_ISO,
                zeppFresh = true,
                healthFresh = true,
                summary = summary,
            ),
        )
    }

    private fun item(name: String, qty: Double, unit: String, kcal: Double, p: Double, c: Double, f: Double) =
        FoodItemRecord(name, qty, unit, kcal, p, c, f, null, null)

    private fun meal(id: String, type: String, items: List<FoodItemRecord>) =
        FoodMealRecord(id, TODAY_ISO, type, "app", null, id, items)

    /** Diario giornata piena: tutti e sei i pasti con voci reali; totale 1.240 kcal (coerente con la Home). */
    fun fullDayDiary(): DayDiary = DayDiary(
        TODAY_ISO,
        listOf(
            meal("fx-breakfast", "breakfast", listOf(item("Yogurt Müller Maracuja", 200.0, "g", 136.0, 24.8, 7.0, 0.8))),
            meal("fx-postworkout", "postworkout", listOf(item("Whey protein", 30.0, "g", 120.0, 24.0, 3.0, 1.0))),
            meal("fx-lunch", "lunch", listOf(
                item("Pasta", 100.0, "g", 350.0, 12.0, 70.0, 2.0),
                item("Petto di pollo", 150.0, "g", 165.0, 31.0, 0.0, 3.6),
            )),
            meal("fx-snack", "snack", listOf(item("Mela", 180.0, "g", 95.0, 0.5, 25.0, 0.3))),
            meal("fx-dinner", "dinner", listOf(item("Salmone", 150.0, "g", 280.0, 30.0, 0.0, 17.0))),
            meal("fx-prenanna", "prenanna", listOf(item("Latte", 200.0, "ml", 94.0, 6.6, 9.6, 2.0))),
        ),
    )

    fun fullDayDiarioState(): DiarioState = buildDiario(TODAY_ISO, fullDayDiary(), 2199.0)

    /** Evoluzione giornata piena: tre fonti collegate, testi utente alle lunghezze massime realistiche. */
    fun fullDayEvoluzioneState(): EvoluzioneUiState = EvoluzioneUiState(
        headerText = "Evoluzione — le tue fonti dati",
        syncText = "Ultima sincronizzazione: oggi 13:47",
        rows = listOf(
            SourceRow(
                label = "Google Health (Fitbit Air)", connected = true,
                statusText = "Collegata · ultima sincronizzazione oggi 13:47",
                providesText = "Passi, distanza, battito, sonno, SpO2 e calorie dal Fitbit Air",
                howItConnects = "Si collega da sola tramite il server, anche a telefono spento",
                note = null,
            ),
            SourceRow(
                label = "Health Connect", connected = true,
                statusText = "Collegata · permessi concessi",
                providesText = "Calorie totali e dati sul telefono, come riscontro e riserva",
                howItConnects = "Lettura sul telefono quando apri l'app",
                note = null,
            ),
            SourceRow(
                label = "Bilancia Zepp", connected = true,
                statusText = "Collegata · ultima pesata oggi 07:02",
                providesText = "Peso, grasso, muscolo, acqua, ossa e grasso viscerale",
                howItConnects = "La bilancia invia da sola le pesate, il telefono non serve",
                note = "Ultima scheda della pagina: tutte le fonti previste sono collegate",
            ),
        ),
        connectedCount = 3,
    )

    private fun planExercise(pos: Int, name: String, sets: Int, reps: String, rest: Int) =
        PlanExerciseRecord(pos, name, sets, reps, null, rest, null)

    private fun planDay(pos: Int, label: String, exercises: List<PlanExerciseRecord>) =
        PlanDayRecord(pos, label, exercises)

    /** Allenamento giornata piena: scheda NUOVA attiva, 4 giornate, proposta Gambe A (6 esercizi · 17 serie). */
    fun fullDayAllenamentoState(): AllenamentoState {
        val gambeA = planDay(0, "Gambe A", listOf(
            planExercise(0, "Hack squat", 3, "8-12", 150),
            planExercise(1, "Leg press", 3, "10-12", 120),
            planExercise(2, "Leg extension", 3, "12-15", 90),
            planExercise(3, "Leg curl sdraiato", 2, "12-15", 90),
            planExercise(4, "Hip thrust", 3, "8-10", 120),
            planExercise(5, "Polpacci in piedi", 3, "12-15", 60),
        ))
        val plan = WorkoutPlanRecord(
            id = "fx-plan-nuova", name = "NUOVA", notes = null, isActive = true,
            createdAt = "2026-12-20T07:00:00Z", updatedAt = "2026-12-25T07:00:00Z",
            days = listOf(
                gambeA,
                planDay(1, "Upper A", listOf(planExercise(0, "Panca piana", 3, "6-8", 150), planExercise(1, "Rematore", 3, "8-10", 120))),
                planDay(2, "Gambe B", listOf(planExercise(0, "Squat", 3, "6-8", 180), planExercise(1, "Stacco rumeno", 3, "8-10", 150))),
                planDay(3, "Upper B", listOf(planExercise(0, "Military press", 3, "8-10", 120), planExercise(1, "Lat machine", 3, "10-12", 90))),
            ),
        )
        return buildAllenamento(AllenamentoInput(listOf(plan), emptyList(), TODAY_ISO))
    }

    private fun sessionExercise(pos: Int, name: String, rest: Int, sets: List<ExerciseSetRecord>) =
        SessionExerciseRecord(pos, name, rest, null, sets)

    private fun sessionSet(pos: Int, reps: Int?, kg: Double?, done: Boolean) =
        ExerciseSetRecord(pos, reps, kg, done, null)

    /** Seduta giornata piena: Gambe A in corso, 1/17 serie completate, battito live valorizzato. */
    fun fullDaySedutaState(): SedutaState {
        val session = WorkoutSessionRecord(
            id = "fx-session-gambe-a", planId = "fx-plan-nuova", planDayPosition = 0,
            planDayLabel = "Gambe A", sessionDate = TODAY_ISO,
            startedAt = "2026-12-26T06:00:00Z", endedAt = null,
            status = SessionStatus.ACTIVE, notes = null,
            exercises = listOf(
                sessionExercise(0, "Hack squat", 150, listOf(
                    sessionSet(0, 8, 100.0, true), sessionSet(1, 8, 100.0, false), sessionSet(2, 8, 100.0, false))),
                sessionExercise(1, "Leg press", 120, listOf(
                    sessionSet(0, 10, 180.0, false), sessionSet(1, 10, 180.0, false), sessionSet(2, 10, 180.0, false))),
                sessionExercise(2, "Leg extension", 90, listOf(
                    sessionSet(0, 12, 55.0, false), sessionSet(1, 12, 55.0, false), sessionSet(2, 12, 55.0, false))),
                sessionExercise(3, "Leg curl sdraiato", 90, listOf(
                    sessionSet(0, 12, 40.0, false), sessionSet(1, 12, 40.0, false))),
                sessionExercise(4, "Hip thrust", 120, listOf(
                    sessionSet(0, 8, 120.0, false), sessionSet(1, 8, 120.0, false), sessionSet(2, 8, 120.0, false))),
                sessionExercise(5, "Polpacci in piedi", 60, listOf(
                    sessionSet(0, 12, 60.0, false), sessionSet(1, 12, 60.0, false), sessionSet(2, 12, 60.0, false))),
            ),
        )
        return buildSeduta(session, previous = null, targetRepsByExercise = mapOf(
            "hack squat" to "8-12", "leg press" to "10-12", "leg extension" to "12-15",
            "leg curl sdraiato" to "12-15", "hip thrust" to "8-10", "polpacci in piedi" to "12-15",
        ))
    }

    const val SEDUTA_HR_TEXT: String = "♥ 78 bpm"
}
