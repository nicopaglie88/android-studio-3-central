import it.evoluzione.evo4.ui.prove.*
/** Passo 431 (fronte 6): scenario schermate_chiave esteso alla provenienza fallimenti stantia; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("431") && it.contains("PROVENIENZA") && it.contains("STANTIA") }) { "asserzione provenienza stantia (431) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate431Check OK")
}
