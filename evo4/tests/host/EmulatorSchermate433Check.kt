import it.evoluzione.evo4.ui.prove.*
/** Passo 433 (fronte 6): scenario schermate_chiave esteso all'avviso secondario slot breve; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("433") && it.contains("SLOT BREVE") && it.contains("secondario") }) { "asserzione avviso secondario slot breve (433) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate433Check OK")
}
