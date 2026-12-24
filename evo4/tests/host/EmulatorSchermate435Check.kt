import it.evoluzione.evo4.ui.prove.*
/** Passo 435 (fronte 6): scenario schermate_chiave esteso alla nota di stantio dello slot storico; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("435") && it.contains("SLOT STORICO") && it.contains("STANTIO") }) { "asserzione nota stantio slot storico (435) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate435Check OK")
}
