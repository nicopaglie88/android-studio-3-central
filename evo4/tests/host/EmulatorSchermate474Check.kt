import it.evoluzione.evo4.ui.prove.*
/** Passo 474 (fronte 6): scenario schermate_chiave esteso a barra globale 473 e distanza contenitore 474; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("473") && it.contains("GLOBALE") && it.contains("Open Food Facts") }) { "asserzione 473 mancante" }
    check(s.assertions.any { it.contains("474") && it.contains("floatingBarContainerClearanceDp") }) { "asserzione 474 mancante" }
    check(s.assertions.any { it.contains("472") }) { "asserzioni precedenti perse" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate474Check OK")
}
