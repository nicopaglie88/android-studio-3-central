import it.evoluzione.evo4.ui.prove.*
/** Passo 442 (fronte 6): scenario schermate_chiave esteso alla guardia di sessione del ripristino dentro il giro; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("442") && it.contains("GUARDIA DI SESSIONE") && it.contains("DENTRO IL GIRO") && it.contains("non resuscita") }) { "asserzione guardia di sessione ripristino dentro il giro (442) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate442Check OK")
}
