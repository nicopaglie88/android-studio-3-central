import it.evoluzione.evo4.ui.prove.*
/** Passo 459 (fronte 6): scenario schermate_chiave esteso al fascio avvisi dentro il giro da un'unica scelta pura con un unico istante; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("459") && it.contains("UN'UNICA SCELTA PURA") && it.contains("noticeRestoreBundleInRound") && it.contains("un solo istante") }) { "asserzione fascio avvisi in-giro scelta pura unico istante (459) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate459Check OK")
}
