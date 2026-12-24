import it.evoluzione.evo4.ui.prove.*
/** Passo 443 (fronte 6): scenario schermate_chiave esteso alla guardia di sessione degli avvisi dentro il giro; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("443") && it.contains("GUARDIA DI SESSIONE") && it.contains("AVVISI DENTRO IL GIRO") && it.contains("non resuscita") }) { "asserzione guardia di sessione avvisi dentro il giro (443) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate443Check OK")
}
