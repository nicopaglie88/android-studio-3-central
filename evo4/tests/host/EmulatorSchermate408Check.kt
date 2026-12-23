import it.evoluzione.evo4.ui.prove.*

/** Passo 408 (B, fronte 6): scenario schermate_chiave esteso a sforzo/respiro e freschezza live; conteggi piano invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("408") && it.contains("respiro n.d.") }) {
        "asserzione sforzo/respiro (408) mancante" }
    check(s.assertions.any { it.contains("408") && it.contains("verde <= 10 s") }) {
        "asserzione freschezza live (408) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate408Check OK")
}
