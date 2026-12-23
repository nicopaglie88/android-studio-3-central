import it.evoluzione.evo4.ui.prove.*

/** Passo 411 (B, fronte 6): scenario schermate_chiave esteso alla base FC riposo; conteggi piano invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("411") && it.contains("resting_hr_bpm") }) {
        "asserzione base FC riposo (411) mancante" }
    check(s.assertions.any { it.contains("411") && it.contains("7 giorni") }) {
        "asserzione minimo giorni base (411) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate411Check OK")
}
