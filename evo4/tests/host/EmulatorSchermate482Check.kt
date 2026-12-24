import it.evoluzione.evo4.ui.prove.*
/** Passo 482: scenario schermate_chiave esteso alla checklist 799; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("482") && it.contains("799") && it.contains("NOV-799-ESTENSIONE") }) { "asserzione 482 checklist 799 mancante" }
    check(s.assertions.any { it.contains("784-799") && it.contains("15 voci") }) { "asserzione checklist aggiornata a 15 voci 784-799 mancante" }
    check(s.assertions.any { it.contains("481") }) { "asserzioni precedenti perse" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate482Check OK")
}
