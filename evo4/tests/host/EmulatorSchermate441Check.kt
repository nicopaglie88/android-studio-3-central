import it.evoluzione.evo4.ui.prove.*
/** Passo 441 (fronte 6): scenario schermate_chiave esteso alla deduplica dell'avviso storico nei giri brevi; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("441") && it.contains("DENTRO IL GIRO") && it.contains("Avviso slot storico") && it.contains("duplicato") }) { "asserzione deduplica avviso storico nei giri brevi (441) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate441Check OK")
}
