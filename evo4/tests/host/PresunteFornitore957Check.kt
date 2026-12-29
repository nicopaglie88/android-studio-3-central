import it.evoluzione.evo4.data.model.DailyValueRecord
import it.evoluzione.evo4.data.model.DaySnapshot
import it.evoluzione.evo4.ui.home.computeEnergyBalanceWithExercise
import it.evoluzione.evo4.ui.home.presunteDaIngredienti
import it.evoluzione.evo4.ui.home.ProfiloPresunte
import it.evoluzione.evo4.ui.home.presunteDelGiorno
import java.io.File
import kotlin.math.abs

/**
 * Lotto 957 (D1, dossier unico) — FORNITORE UNICO DELLE PRESUNTE.
 * Scritto PRIMA dell'implementazione (rosso: fornitore assente).
 * Guardia valori: a parita' di istantanea i numeri del fornitore
 * sono IDENTICI alla chiamata motore diretta usata prima dai singoli
 * punti (nessun cambio di formula/valori), e fissati su casi noti:
 * profilo Nicola (169 cm, 1988, M), peso 88,85 -> BMR 1759,75;
 * attive HC 247 + sessioni 1226 = efficaci 1473 -> presunte 3232,75;
 * soFar a 720 min = 879,875 + 1473 = 2352,875.
 */
private fun snap(date: String, vararg v: Pair<String, Double>): DaySnapshot =
    DaySnapshot(date, v.map { DailyValueRecord(it.first, date, it.second, null, "test") }
        .associateBy { it.parameterCode })

fun main() {
    val history = listOf("2026-12-20" to 90.0, "2026-12-25" to 88.85, "2026-12-28" to 87.0)
    val day = snap("2026-12-27",
        "active_calories_kcal" to 247.0, "exercise_calories_kcal" to 1226.0,
        "total_calories_kcal" to 3000.0)

    // (a)+(b) fornitore da snapshot == motore diretto == valori fissati.
    // Peso scelto: ultima pesata <= 2026-12-27 = 88,85 (quella del 28 NON entra).
    val viaFornitore = presunteDelGiorno(day, history, ProfiloPresunte(169, 1988, "M"), 720)
    check(viaFornitore != null) { "fornitore: bilancio atteso" }
    check(abs(viaFornitore!!.bmrKcal - 1759.75) < 1e-9) { "BMR fissato: ${viaFornitore.bmrKcal}" }
    check(abs(viaFornitore.projectedKcal - 3232.75) < 1e-9) { "presunte fissate: ${viaFornitore.projectedKcal}" }
    check(abs(viaFornitore.soFarKcal - 2352.875) < 1e-9) { "soFar fissato: ${viaFornitore.soFarKcal}" }
    val diretto = computeEnergyBalanceWithExercise(88.85, 169, 1988, "M", "2026-12-27", 720,
        247.0, 1226.0, 3000.0)
    check(viaFornitore == diretto) { "fornitore == motore diretto (stessa istantanea)" }

    // (a2) ingresso da ingredienti estratti == stesso valore.
    val viaIngredienti = presunteDaIngredienti(88.85, 169, 1988, "M", "2026-12-27", 720,
        247.0, 1226.0, 3000.0)
    check(viaIngredienti == diretto) { "presunteDaIngredienti == motore diretto" }

    // (c) giorno intero (1440): soFar == presunte.
    val full = presunteDelGiorno(day, history, ProfiloPresunte(169, 1988, "M"), 1440)!!
    check(abs(full.soFarKcal - full.projectedKcal) < 1e-9) { "1440 min: soFar == presunte" }

    // (d) null onesti.
    check(presunteDelGiorno(null, history, ProfiloPresunte(169, 1988, "M"), 720) == null) { "snapshot null = null" }
    check(presunteDelGiorno(day, history, ProfiloPresunte(null, 1988, "M"), 720) == null) { "profilo incompleto = null" }
    check(presunteDelGiorno(snap("2026-12-27"), history, ProfiloPresunte(169, 1988, "M"), 720) == null) { "nessuna fonte = null" }
    check(presunteDelGiorno(day, emptyList(), ProfiloPresunte(169, 1988, "M"), 720) == null) { "nessuna pesata = null" }

    // (e) ripiego da totali via fornitore == motore diretto, flag dichiarato.
    val noActive = snap("2026-12-27", "total_calories_kcal" to 3000.0)
    val fb = presunteDelGiorno(noActive, history, ProfiloPresunte(169, 1988, "M"), 720)
    val fbDiretto = computeEnergyBalanceWithExercise(88.85, 169, 1988, "M", "2026-12-27", 720,
        null, null, 3000.0)
    check(fb != null && fb == fbDiretto && fb.activeFromTotalFallback) { "riplego totali via fornitore: $fb" }

    // (f) censimento statico: nessun file di produzione fuori dal
    // fornitore chiama piu' computeEnergyBalanceWithExercise.
    val root = File("app/src/main/java")
    val offenders = root.walkTopDown().filter { it.isFile && it.name.endsWith(".kt") }
        .filter { it.name != "EnergyBalanceLogic.kt" }
        .filter { it.readText().contains("computeEnergyBalanceWithExercise") }
        .map { it.path }.toList()
    check(offenders.isEmpty()) { "assemblaggi fuori dal fornitore: $offenders" }

    println("PresunteFornitore957Check OK")
}
