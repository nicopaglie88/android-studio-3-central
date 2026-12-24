import it.evoluzione.evo4.ui.prove.*
/** Passo 472 (fronte 6): scenario schermate_chiave esteso all'alimentazione widget dalla Home dashboard; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("472") && it.contains("WIDGET") && it.contains("LED verde") }) { "asserzione widget dashboard (472) mancante" }
    check(s.assertions.any { it.contains("471") || it.contains("470") }) { "asserzioni precedenti perse" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate472Check OK")
}
