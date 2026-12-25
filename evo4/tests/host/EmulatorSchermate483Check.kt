import it.evoluzione.evo4.ui.prove.*
/** Passo 483: scenario schermate_chiave esteso alla chat Diario subito visibile e alla checklist 801; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("483") && it.contains("FoodChatLoadLogic") && it.contains("SUBITO") }) { "asserzione 483 chat Diario mancante" }
    check(s.assertions.any { it.contains("483") && it.contains("NOV-801-CHAT-DIARIO") }) { "asserzione 483 checklist 801 mancante" }
    check(s.assertions.any { it.contains("784-878") && it.contains("55 voci") }) { "asserzione checklist aggiornata a 18 voci 784-804 mancante" }
    check(s.assertions.any { it.contains("482") }) { "asserzioni precedenti perse" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate483Check OK")
}
