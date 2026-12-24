import it.evoluzione.evo4.ui.prove.*
/** Passo 436 (fronte 6): scenario schermate_chiave esteso al ripristino dentro il giro allineato all'apertura; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("436") && it.contains("DENTRO IL GIRO") && it.contains("STANTIO") }) { "asserzione ripristino dentro il giro (436) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate436Check OK")
}
