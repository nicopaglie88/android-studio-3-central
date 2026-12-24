import it.evoluzione.evo4.ui.prove.*
/** Passo 479: scenario schermate_chiave esteso al tasto «Aggiorna» entrambi i canali; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("479") && it.contains("AGGIORNA") && it.contains("ManualRefreshLogic") }) { "asserzione 479 tasto Aggiorna mancante" }
    check(s.assertions.any { it.contains("478") }) { "asserzioni precedenti perse" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate479Check OK")
}
