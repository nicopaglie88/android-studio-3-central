import it.evoluzione.evo4.ui.prove.*
/** Passo 434 (fronte 6): scenario schermate_chiave esteso all'esito secondario slot breve; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("434") && it.contains("SLOT BREVE") && it.contains("secondario") }) { "asserzione esito secondario slot breve (434) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate434Check OK")
}
