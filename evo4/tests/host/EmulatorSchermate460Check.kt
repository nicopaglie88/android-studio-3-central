import it.evoluzione.evo4.ui.prove.*
/** Passo 460 (fronte 6): scenario schermate_chiave esteso al fascio testi fallimenti da un'unica scelta pura con un unico istante; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("460") && it.contains("UN'UNICA SCELTA PURA") && it.contains("failureTextsFresh") && it.contains("un solo istante") }) { "asserzione fascio testi fallimenti scelta pura unico istante (460) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate460Check OK")
}
