import it.evoluzione.evo4.ui.prove.*
/** Passo 428 (fronte 6): scenario schermate_chiave esteso alla cronologia stantia risolta; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("428") && it.contains("STANTIA") && it.contains("RISOLTA") }) { "asserzione stantia risolta (428) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate428Check OK")
}
