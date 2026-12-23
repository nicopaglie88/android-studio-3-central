import it.evoluzione.evo4.ui.prove.*

/** Passo 423 (fronte 6): scenario schermate_chiave esteso alla persistenza dell'esito ripresa; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("423") && it.contains("PERSISTE") && it.contains("ripresa grezzi") }) { "asserzione persistenza esito (423) mancante" }
    check(s.assertions.any { it.contains("423") && it.contains("stantio") }) { "asserzione no esito stantio (423) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate423Check OK")
}
