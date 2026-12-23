import it.evoluzione.evo4.ui.prove.*
/** Passo 430 (fronte 6): scenario schermate_chiave esteso all'eta' fallimenti stantia; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("430") && it.contains("ETA'") && it.contains("STANTIA") }) { "asserzione eta' stantia (430) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate430Check OK")
}
