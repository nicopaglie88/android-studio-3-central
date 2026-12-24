import it.evoluzione.evo4.ui.prove.*
/** Passo 478: scenario schermate_chiave esteso alla checklist 784-794 (12 voci); conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("478") && it.contains("793-794") }) { "asserzione 478 checklist mancante" }
    check(s.assertions.any { it.contains("475+478") && it.contains("12 voci") }) { "asserzione checklist aggiornata a 12 voci mancante" }
    check(s.assertions.any { it.contains("477") }) { "asserzioni precedenti perse" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate478Check OK")
}
