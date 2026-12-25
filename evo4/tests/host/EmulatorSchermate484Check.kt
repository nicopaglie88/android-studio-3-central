import it.evoluzione.evo4.ui.prove.*
/** Passo 484: scenario schermate_chiave esteso al nuovo layout Diario e alla checklist 802; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("484") && it.contains("6 pasti") }) { "asserzione 484 layout Diario mancante" }
    check(s.assertions.any { it.contains("484") && it.contains("NOV-802-DIARIO6") }) { "asserzione 484 checklist 802 mancante" }
    check(s.assertions.any { it.contains("784-848") && it.contains("44 voci") }) { "asserzione checklist aggiornata a 18 voci 784-804 mancante" }
    check(s.assertions.any { it.contains("483") }) { "asserzioni precedenti perse" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate484Check OK")
}
