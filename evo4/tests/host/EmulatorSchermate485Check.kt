import it.evoluzione.evo4.ui.prove.*
/** Passo 485: scenario schermate_chiave esteso agli ingressi chat a un tap e alla checklist 804; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("485") && it.contains("UN TAP") }) { "asserzione 485 ingressi chat mancante" }
    check(s.assertions.any { it.contains("485") && it.contains("SCANNER BARCODE") }) { "asserzione 485 scanner mancante" }
    check(s.assertions.any { it.contains("485") && it.contains("NOV-804-DIARIO-INPUT") }) { "asserzione 485 checklist 804 mancante" }
    check(s.assertions.any { it.contains("784-853") && it.contains("46 voci") }) { "asserzione checklist aggiornata a 18 voci 784-804 mancante" }
    check(s.assertions.any { it.contains("484") }) { "asserzioni precedenti perse" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate485Check OK")
}
