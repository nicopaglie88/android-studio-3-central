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
}
