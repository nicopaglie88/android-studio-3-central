import it.evoluzione.evo4.ui.home.DashboardLogic
import it.evoluzione.evo4.ui.home.DashboardSummary
import java.io.File

fun ck624(cond: Boolean, msg: String) { if (!cond) throw AssertionError("Dashboard624Check: $msg") }

/**
 * Lotto 624 (disegno 22 approvato da Nicola 2026-12-26 13:44):
 * Dashboard senza banner «Allenamento attivo» e senza anello
 * Bilancio; delta numero grande + barra lineare; senza motore =
 * riga compatta di attesa, mai N/D gigante; Sonno·Salute in due
 * righe piene a tutta larghezza.
 */
fun main() {
    fun sum(delta: Double?, soFar: Double?, proj: Double?) = DashboardSummary(
        intakeKcal = 1196.0, soFarKcal = soFar, projectedKcal = proj, deltaKcal = delta,
        proteinG = 96.0, carbsG = 148.0, fatG = 41.0,
        proteinGoalG = 170, carbsGoalG = 275, fatGoalG = 80,
        cardioMin = 13.0, strengthMin = 0.0,
        sleepText = "9h 01m · FC riposo 64 · HRV 76 ms",
        sleepEffPct = 98.0, activeTotalMin = 92.0,
        restingHrBpm = 64.0, hrvMs = 76.0, spo2Pct = 97.0)

    // Lotto 786 (E58): fixture aggiornata alla convenzione segno unico
    // (delta = presunto 3.060 − assunte 1.196 = +1.864 = deficit atteso);
    // prima il summary si costruiva con la convenzione opposta.
    val full = sum(1864.0, 1237.0, 3060.0)
    ck624(DashboardLogic.balanceAvailable(full), "motore completo = bilancio disponibile")
    ck624(DashboardLogic.deltaText(full.deltaKcal).contains("1.864"), "delta numero: ${DashboardLogic.deltaText(full.deltaKcal)}")
    ck624(DashboardLogic.deltaTag(full.deltaKcal) == "DEFICIT ATTESO", "tag deficit")
    val frac = DashboardLogic.intakeFraction(full)
    ck624(frac > 0.38f && frac < 0.40f, "barra lineare assunte/obiettivo ~39%: $frac")

    // Senza motore: NON disponibile e riga compatta onesta.
    val noEngine = sum(null, null, null)
    ck624(!DashboardLogic.balanceAvailable(noEngine), "senza motore = bilancio non disponibile")
    ck624(!DashboardLogic.balanceAvailable(null), "summary assente = bilancio non disponibile")
    val pending = DashboardLogic.balancePendingText(noEngine)
    ck624(pending.startsWith("Bilancio in attesa") && !pending.contains("N/D"), "riga attesa compatta senza N/D gigante: $pending")
    ck624(DashboardLogic.balancePendingText(null).startsWith("Bilancio in attesa"), "attesa anche senza summary")

    // Sonno·Salute: due righe piene del disegno 22.
    val lines = DashboardLogic.sleepHealthLines(full)
    ck624(lines.size == 2, "due righe sonno-salute")
    ck624(lines[0] == "Sonno 9h 01m · efficienza 98%", "riga 1: ${lines[0]}")
    ck624(lines[1] == "FC riposo 64 · HRV 76 ms · SpO2 97%", "riga 2: ${lines[1]}")
    val nd = DashboardLogic.sleepHealthLines(null)
    ck624(nd[0] == "Sonno N/D" && nd[1].contains("N/D"), "assenti = N/D puntuali: $nd")

    // Schermata: niente banner, niente anello, struttura 22.
    val screen = File("app/src/main/java/it/evoluzione/evo4/ui/home/DashboardScreen.kt").readText()
    ck624(!screen.contains("Allenamento attivo ·") && !screen.contains("Block.ACTIVE_WORKOUT"), "banner allenamento attivo TOLTO dalla Dashboard")
    ck624(!screen.contains("RingBox") && !screen.contains("drawArc"), "anello Bilancio TOLTO")
    ck624(screen.contains("DashboardLogic.BALANCE_LABEL") && screen.contains("DashboardLogic.balancePendingText"), "bilancio 22 dalla logica")
    // Lotto 727 (E40-a): macro FUORI dalla facciata (restano nel
    // Diario, rotta del tap Bilancio); resta il sonno-salute.
    ck624(screen.contains("DashboardLogic.sleepHealthLines") && !screen.contains("MacroBar624"), "sonno-salute in schermata, macro spostate nel dettaglio (E40-a)")
    ck624(DashboardLogic.BALANCE_LABEL == "BILANCIO DI OGGI", "etichetta bilancio")
    println("Dashboard624Check OK")
}
