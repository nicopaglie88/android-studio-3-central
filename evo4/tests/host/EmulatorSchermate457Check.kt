import it.evoluzione.evo4.ui.prove.*
/** Passo 457 (fronte 6): scenario schermate_chiave esteso al fascio avviso all'apertura da un'unica scelta pura con un unico istante; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("457") && it.contains("UN'UNICA SCELTA PURA") && it.contains("noticeBundleAtOpen") && it.contains("un solo istante") }) { "asserzione fascio avviso apertura scelta pura unico istante (457) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate457Check OK")
}
