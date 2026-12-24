import it.evoluzione.evo4.ui.prove.*
/** Passo 486: scenario schermate_chiave esteso all'asserzione «rimuovi pasto»; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("486") && it.contains("rimuovi pasto") && it.contains("canRemoveMeal") }) { "asserzione 486 mancante" }
    check(s.assertions.any { it.contains("485") }) { "asserzioni precedenti perse" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate486Check OK")
}
