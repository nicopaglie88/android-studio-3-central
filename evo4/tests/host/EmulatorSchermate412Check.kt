import it.evoluzione.evo4.ui.prove.*

/** Passo 412 (B, fronte 6): scenario schermate_chiave esteso al rinnovo sessione; conteggi piano invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("412") && it.contains("refresh token") }) {
        "asserzione rinnovo sessione (412) mancante" }
    check(s.assertions.any { it.contains("412") && it.contains("mai un rinnovo presunto") }) {
        "asserzione onesta rinnovo (412) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate412Check OK")
}
