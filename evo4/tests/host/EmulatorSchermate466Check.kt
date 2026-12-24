import it.evoluzione.evo4.ui.prove.*
/** Passo 466 (fronte 6): scenario schermate_chiave esteso ai record persistiti del giro con lo stesso istante unico del giro; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("466") && it.contains("LO STESSO ISTANTE UNICO DEL GIRO") && it.contains("roundNowEpochMillis") && it.contains("recordRawResume") && it.contains("recordRawRoundTrip") && it.contains("serializeOutcome") }) { "asserzione record persistiti del giro unico istante (466) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate466Check OK")
}
