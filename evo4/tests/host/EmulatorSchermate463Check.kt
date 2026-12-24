import it.evoluzione.evo4.ui.prove.*
/** Passo 463 (fronte 6): scenario schermate_chiave esteso al ripristino dentro il giro con lo stesso istante unico del giro; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("463") && it.contains("LO STESSO ISTANTE UNICO DEL GIRO") && it.contains("ensureRawResumeRestored") && it.contains("outcomeRestoreBundleInRound") && it.contains("restoreFrom") }) { "asserzione ripristino in-giro unico istante (463) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate463Check OK")
}
