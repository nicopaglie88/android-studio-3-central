import it.evoluzione.evo4.ui.prove.*
/** Passo 458 (fronte 6): scenario schermate_chiave esteso al fascio esito dentro il giro da un'unica scelta pura con un unico istante; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("458") && it.contains("UN'UNICA SCELTA PURA") && it.contains("outcomeRestoreBundleInRound") && it.contains("un solo istante") }) { "asserzione fascio esito in-giro scelta pura unico istante (458) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate458Check OK")
}
