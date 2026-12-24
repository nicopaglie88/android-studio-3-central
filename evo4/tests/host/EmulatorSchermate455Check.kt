import it.evoluzione.evo4.ui.prove.*
/** Passo 455 (fronte 6): scenario schermate_chiave esteso ai compagni esito all'apertura da un'unica scelta pura; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("455") && it.contains("UN'UNICA SCELTA PURA") && it.contains("outcomeCompanionsAtOpen") && it.contains("mai due chiamate slegate") }) { "asserzione compagni esito apertura scelta pura (455) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate455Check OK")
}
