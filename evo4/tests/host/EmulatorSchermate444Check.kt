import it.evoluzione.evo4.ui.prove.*
/** Passo 444 (fronte 6): scenario schermate_chiave esteso al fascio avvisi consapevole dello slot; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("444") && it.contains("CONSAPEVOLE DELLO SLOT") && it.contains("FASCIO AVVISI DENTRO IL GIRO") && it.contains("nessun valore restituito va ignorato") }) { "asserzione fascio avvisi consapevole dello slot (444) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate444Check OK")
}
