import it.evoluzione.evo4.ui.prove.*
/** Passo 429 (fronte 6): scenario schermate_chiave esteso ai conteggi fallimenti stanti; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("429") && it.contains("CONTEGGI") && it.contains("STANTI") }) { "asserzione conteggi stanti (429) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate429Check OK")
}
