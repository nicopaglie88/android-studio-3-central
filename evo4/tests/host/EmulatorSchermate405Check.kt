import it.evoluzione.evo4.ui.prove.*

/** Passo 405 (B, fronte 6): scenario schermate_chiave esteso ai singolari delle fasce di eta' (1 ora / 1 giorno); conteggi piano invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("405") && it.contains("singolare corretto") }) {
        "asserzione singolari eta' (405) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate405Check OK")
}
