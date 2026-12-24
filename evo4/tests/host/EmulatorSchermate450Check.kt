import it.evoluzione.evo4.ui.prove.*
/** Passo 450 (fronte 6): scenario schermate_chiave esteso al fascio avvisi consapevole di entrambi i custodi; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("450") && it.contains("ENTRAMBI I CUSTODI") && it.contains("custode DEL GIRO") && it.contains("mai i due custodi confusi") }) { "asserzione fascio entrambi i custodi (450) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate450Check OK")
}
