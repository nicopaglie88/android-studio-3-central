import it.evoluzione.evo4.ui.prove.*
/** Passo 481: scenario schermate_chiave esteso alla checklist 798; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("481") && it.contains("798") && it.contains("NOV-798-AGGIORNA-HOME") }) { "asserzione 481 checklist 798 mancante" }
    check(s.assertions.any { it.contains("784-798") && it.contains("14 voci") }) { "asserzione checklist aggiornata a 14 voci 784-798 mancante" }
    check(s.assertions.any { it.contains("480") }) { "asserzioni precedenti perse" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate481Check OK")
}
