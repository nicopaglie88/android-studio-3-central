import it.evoluzione.evo4.ui.home.*

/**
 * Lotti 692+693 (E43+E44, metodo N — regressione PRIMA della correzione):
 * fuga classe DATI del 2026-12-27 (audit numeri): Dashboard Presunte 2.007
 * perche' le 1.226 kcal delle sessioni (metricsSummary Google) non
 * entravano nel motore, e Diario con obiettivo 3.312 (totale cumulativo,
 * altra definizione). Dati REALI del 2026-12-27: BMR Mifflin 1.759,75
 * (88,85 kg, 169 cm, nato 1988, M), attive HC ≈247, sessioni 1.226.
 * Atteso dopo la correzione: attive efficaci 247+1.226=1.473, presunto
 * 1.759,75+1.473=3.232,75 (riconciliazione audit: 3.250–3.450 con la
 * quota di attivita' residua del pomeriggio).
 */
fun main() {
    // Attive efficaci: somma delle fonti disgiunte presenti.
    check(kotlin.math.abs(effectiveActiveKcal(247.0, 1226.0)!! - 1473.0) < 0.01) {
        "E43 attive efficaci = HC 247 + sessioni 1226 = 1473: ${effectiveActiveKcal(247.0, 1226.0)}" }
    check(kotlin.math.abs(effectiveActiveKcal(null, 1226.0)!! - 1226.0) < 0.01) {
        "E43 senza HC: sole sessioni" }
    check(kotlin.math.abs(effectiveActiveKcal(247.0, null)!! - 247.0) < 0.01) {
        "E43 senza sessioni: solo HC (comportamento pre-E43 invariato)" }
    check(effectiveActiveKcal(null, null) == null) {
        "E43 nessuna fonte: null onesto, mai attive inventate" }
    check(effectiveActiveKcal(-5.0, 1226.0) == null) { "E43 attive negative: dato invalido, null" }

    // Motore completo coi dati reali del 27/12 alle 11:36 (696 minuti).
    val bal = computeEnergyBalanceWithExercise(88.85, 169, 1988, "M", "2026-12-27", 696,
        activeKcal = 247.0, exerciseKcal = 1226.0, totalKcal = 3312.0)
    check(bal != null && kotlin.math.abs(bal.projectedKcal - 3232.75) < 0.01) {
        "E43 presunto = BMR 1759,75 + 1473 = 3232,75 (era 2007): ${bal?.projectedKcal}" }
    check(bal != null && kotlin.math.abs(bal.soFarKcal - (1759.75 * 696.0 / 1440.0 + 1473.0)) < 0.01) {
        "E43 consumate finora = pro-rata + attive efficaci: ${bal?.soFarKcal}" }
    check(bal != null && !bal.activeFromTotalFallback && kotlin.math.abs(bal.exerciseKcal - 1226.0) < 0.01) {
        "E43 percorso primario, sessioni dichiarate nel bilancio: $bal" }

    // Solo sessioni (HC assente): il motore NON resta N/D.
    val onlyEx = computeEnergyBalanceWithExercise(88.85, 169, 1988, "M", "2026-12-27", 696,
        activeKcal = null, exerciseKcal = 1226.0, totalKcal = null)
    check(onlyEx != null && kotlin.math.abs(onlyEx.projectedKcal - 2985.75) < 0.01) {
        "E43 sole sessioni: presunto = BMR + 1226: ${onlyEx?.projectedKcal}" }

    // Guardia E45 sul ripiego: totale server 2.285,77 alle 11:36 e'
    // INCOERENTE (BMR pro-rata 850,6 + sessioni 1226 = 2076,6 < 2285,77
    // passa; un totale da 1.500 invece e' sotto la soglia: niente ripiego).
    val fbOk = computeEnergyBalanceWithExercise(88.85, 169, 1988, "M", "2026-12-27", 696,
        activeKcal = null, exerciseKcal = 1226.0, totalKcal = 2285.77)
    check(fbOk != null && fbOk.activeFromTotalFallback) {
        "E45 ripiego coerente ammesso e dichiarato: $fbOk" }
    check(fbOk != null && kotlin.math.abs(fbOk.activeKcal - (2285.77 - 1759.75 * 696.0 / 1440.0)) < 0.01) {
        "E45 col ripiego le attive sono le derivate (sessioni NON risommate): ${fbOk?.activeKcal}" }
    val fbBad = computeEnergyBalanceWithExercise(88.85, 169, 1988, "M", "2026-12-27", 696,
        activeKcal = null, exerciseKcal = 1226.0, totalKcal = 1500.0)
    check(fbBad != null && !fbBad.activeFromTotalFallback &&
        kotlin.math.abs(fbBad.projectedKcal - 2985.75) < 0.01) {
        "E45 totale incoerente (1500 < pro-rata+sessioni): ripiego rifiutato, restano le sessioni reali: $fbBad" }
    // Senza HC, senza sessioni e con totale incoerente: N/D onesto.
    check(computeEnergyBalanceWithExercise(88.85, 169, 1988, "M", "2026-12-27", 696,
        activeKcal = null, exerciseKcal = null, totalKcal = 500.0) == null) {
        "E45/E43 nessuna fonte coerente: bilancio null" }

    // E44: il presunto del motore e' l'UNICO obiettivo (Diario e Dashboard
    // leggono lo stesso numero per costruzione: stessa funzione pura).
    val goalDiario = computeEnergyBalanceWithExercise(88.85, 169, 1988, "M", "2026-12-27", 696,
        activeKcal = 247.0, exerciseKcal = 1226.0, totalKcal = 3312.0)?.projectedKcal
    check(goalDiario != null && kotlin.math.abs(goalDiario - 3232.75) < 0.01) {
        "E44 obiettivo unico = presunto motore 3232,75, mai il totale 3312: $goalDiario" }
    println("EnergiaE43Check OK")
}
