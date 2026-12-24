import it.evoluzione.evo4.ui.prove.*
/** Passo 477: scenario schermate_chiave esteso a barra 2 e ricerca nel Diario; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("477") && it.contains("BARRA FLUTTUANTE") }) { "asserzione 477 barra mancante" }
    check(s.assertions.any { it.contains("477") && it.contains("DIARIO") }) { "asserzione 477 diario mancante" }
    check(s.assertions.any { it.contains("476") }) { "asserzioni precedenti perse" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate477Check OK")
}
