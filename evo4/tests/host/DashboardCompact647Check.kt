import it.evoluzione.evo4.ui.home.DashboardLogic
import java.io.File

fun ck647(cond: Boolean, msg: String) { if (!cond) throw AssertionError("DashboardCompact647Check: $msg") }

/**
 * Lotti 647+648 (correzione Dashboard unico piano, verifica remota
 * 2026-12-26 16:18): sul telefono vero (build 902) la Dashboard
 * sfora di ~130-160 dp perche' coi dati veri i testi del Bilancio
 * vanno a capo (sottotitolo 2 righe, Obiettivo a capo, 3 etichette
 * su 2 righe) e la tessera Peso e' alta (sparkline + chip su
 * 2 righe). La fixture 635-644 NON riproduceva la forma reale:
 * niente sparkline/chip nella fixture e sentinella raggiungibile
 * ANCHE scorrendo (il guasto passava).
 * Questo check e' la suite ROSSA sulla 902: richiede le forme
 * compatte a riga singola e la fixture/sentinella rigorose.
 */
fun main() {
    // (a) Bilancio compatto a righe singole.
    // Lotto 727 (E40-a): sottotitolo esplicativo RIMOSSO dalla
    // facciata e celle da 3 a 2 (la terza duplicava la riga
    // Assunte/Obiettivo) — asserzioni aggiornate al piano.
    val ao = DashboardLogic.intakeObjectiveText(0.0, 2203.0)
    ck647(ao == "Assunte 0 · Obiettivo 2.203 kcal", "riga unica Assunte/Obiettivo: '$ao'")
    ck647(DashboardLogic.BALANCE_CELL_LABELS == listOf("Consumate", "Presunte"),
        "etichette statistiche corte a riga singola: ${DashboardLogic.BALANCE_CELL_LABELS}")

    // (b) Tessera Peso: sparkline piu' bassa, chip corta a riga singola
    ck647(DashboardLogic.SPARK_HEIGHT_DP <= 10, "sparkline Peso bassa: ${DashboardLogic.SPARK_HEIGHT_DP} dp")
    val spark = it.evoluzione.evo4.ui.home.buildWeekSparkline(
        java.time.LocalDate.parse("2026-12-26"),
        listOf("2026-12-20" to 88.8, "2026-12-22" to 88.8, "2026-12-24" to 88.8, "2026-12-26" to 88.8))
    val chip = DashboardLogic.weightDeltaChipText(spark)
    ck647(chip != null && chip.length <= 16 && !chip.contains("giorni"),
        "chip peso corta a riga singola: '$chip'")

    // Schermata: nessuna riga del Bilancio/Peso puo' andare a capo
    val screen = File("app/src/main/java/it/evoluzione/evo4/ui/home/DashboardScreen.kt").readText()
    ck647(!screen.contains("BALANCE_SUBTITLE"), "sottotitolo esplicativo fuori dalla facciata (E40-a)")
    ck647(!screen.contains("A fine giornata: dispendio presunto"), "vecchio sottotitolo a 2 righe rimosso")
    ck647(!screen.contains("Obiettivo automatico"), "vecchia riga Obiettivo a capo rimossa")
    ck647(!screen.contains("BalanceCell(\"Consumate finora\"") && !screen.contains("BalanceCell(\"Presunte fine giornata\""),
        "vecchie etichette lunghe rimosse dalle celle del Bilancio")
    ck647(screen.contains("maxLines = 1"), "righe compatte forzate a una riga in schermata")

    // (c) Fixture con la FORMA REALE + sentinella rigorosa (niente scroll)
    val fixture = File("app/src/test/java/it/evoluzione/evo4/screenshots/ScreenshotFixtures.kt").readText()
    ck647(fixture.contains("weightSpark"), "fixture Dashboard con sparkline+chip Peso reali (forma vera del telefono)")
    ck647(fixture.contains("2203.0"), "fixture con Obiettivo reale 2.203 kcal misurato a vista il 2026-12-26 16:18")
    val dashTest = File("app/src/test/java/it/evoluzione/evo4/screenshots/DashboardScreenshotTest.kt").readText()
    ck647(!dashTest.contains("performScrollToNode"),
        "sentinella Dashboard rigorosa: visibile SENZA scorrere (unico piano), niente ripiego scroll")

    val budget = DashboardLogic.facadeBudgetDp()
    ck647(budget <= DashboardLogic.ONE_SCREEN_TARGET_DP, "budget facciata $budget sotto bersaglio ${DashboardLogic.ONE_SCREEN_TARGET_DP}")
    println("DashboardCompact647Check OK: budget $budget dp, riga unica '$ao', chip '$chip'")
}
