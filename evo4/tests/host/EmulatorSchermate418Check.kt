import it.evoluzione.evo4.ui.prove.*

/** Passo 418 (fronte 6): scenario schermate_chiave esteso al cablaggio ripresa in Evoluzione; conteggi piano invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("418") && it.contains("cablata in Evoluzione") && it.contains("STESSA finestra") }) { "asserzione cablaggio ripresa (418) mancante" }
    check(s.assertions.any { it.contains("418") && it.contains("custode e' vuoto") }) { "asserzione custode onesto (418) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate418Check OK")
}
