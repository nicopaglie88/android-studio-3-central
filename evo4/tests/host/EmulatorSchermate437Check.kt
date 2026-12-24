import it.evoluzione.evo4.ui.prove.*
/** Passo 437 (fronte 6): scenario schermate_chiave esteso a secondario e stantio storico dentro il giro; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("437") && it.contains("DENTRO IL GIRO") && it.contains("Esito slot breve") }) { "asserzione secondario/stantio dentro il giro (437) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate437Check OK")
}
