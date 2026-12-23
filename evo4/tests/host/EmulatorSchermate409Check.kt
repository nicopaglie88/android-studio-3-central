import it.evoluzione.evo4.ui.prove.*

/** Passo 409 (B, fronte 6): scenario schermate_chiave esteso a persistenza respiro tick e fusione manuale; conteggi piano invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("409") && it.contains("4 campi") }) {
        "asserzione persistenza respiro/legacy (409) mancante" }
    check(s.assertions.any { it.contains("409") && it.contains("sessione manuale") }) {
        "asserzione fusione manuale respiro (409) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate409Check OK")
}
