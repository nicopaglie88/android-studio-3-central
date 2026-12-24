import it.evoluzione.evo4.ui.prove.*
/** Passo 440 (fronte 6): scenario schermate_chiave esteso all'avviso secondario breve nei giri brevi col primario da ripiego; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("440") && it.contains("DENTRO IL GIRO") && it.contains("Avviso slot breve") }) { "asserzione avviso secondario breve nei giri brevi da ripiego (440) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate440Check OK")
}
