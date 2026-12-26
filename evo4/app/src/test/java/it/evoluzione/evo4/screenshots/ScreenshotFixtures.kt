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
            projectedKcal = 2199.0,
            deltaKcal = -959.0,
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
            balance = BalanceState.Ready(-959.0, 1240.0, 2199.0, true, "Deficit", "Presunte 2.199 − assunte 1.240", 0.56f),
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
}
