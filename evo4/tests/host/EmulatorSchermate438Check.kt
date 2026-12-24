import it.evoluzione.evo4.ui.prove.*
/** Passo 438 (fronte 6): scenario schermate_chiave esteso agli avvisi di ripresa dentro il giro; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("438") && it.contains("DENTRO IL GIRO") && it.contains("Avviso slot breve") }) { "asserzione avvisi dentro il giro (438) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate438Check OK")
}
