import it.evoluzione.evo4.ui.prove.*

/** Passo 410 (B, fronte 6): scenario schermate_chiave esteso al poll respiro HC; conteggi piano invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("410") && it.contains("READ_RESPIRATORY_RATE") }) {
        "asserzione poll respiro HC (410) mancante" }
    check(s.assertions.any { it.contains("410") && it.contains("5 minuti") }) {
        "asserzione freschezza respiro (410) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate410Check OK")
}
