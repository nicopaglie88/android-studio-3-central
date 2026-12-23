import it.evoluzione.evo4.ui.prove.*
/** Passo 425 (fronte 6): scenario schermate_chiave esteso alla scadenza dell'esito ripresa; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("425") && it.contains("SCADENZA") && it.contains("STANTIO") }) { "asserzione scadenza esito (425) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate425Check OK")
}
