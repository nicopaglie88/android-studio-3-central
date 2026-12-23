import it.evoluzione.evo4.ui.prove.*

/** Passo 413 (B, fronte 6): scenario schermate_chiave esteso al rinnovo su 401; conteggi piano invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("413") && it.contains("401") }) { "asserzione rinnovo su 401 (413) mancante" }
    check(s.assertions.any { it.contains("413") && it.contains("mai un secondo rinnovo") }) { "asserzione un solo tentativo (413) mancante" }
    check(s.assertions.any { it.contains("413") && it.contains("403") }) { "asserzione 403 senza rinnovo (413) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate413Check OK")
}
