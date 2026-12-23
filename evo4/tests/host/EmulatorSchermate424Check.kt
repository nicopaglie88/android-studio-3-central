import it.evoluzione.evo4.ui.prove.*

/** Passo 424 (fronte 6): scenario schermate_chiave esteso alla visibilita' all'apertura dell'esito ripresa; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("424") && it.contains("APERTURA") && it.contains("ripresa grezzi") }) { "asserzione visibilita' all'apertura (424) mancante" }
    check(s.assertions.any { it.contains("424") && it.contains("non lo resuscita") }) { "asserzione precedenza sessione (424) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate424Check OK")
}
