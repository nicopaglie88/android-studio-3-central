import it.evoluzione.evo4.ui.prove.*

/** Passo 399 (B, fronte 6): scenario schermate_chiave esteso al ripristino storico fallimenti grezzi (399); conteggi piano invariati. */
fun main() {
    check(EmulatorTestPlan.size == 10) { "scenari attesi 10: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.steps.any { it.contains("ripristino") && it.contains("399") }) { "passo ripristino mancante" }
    check(s.assertions.any { it.contains("ripristinato da sessioni precedenti") && it.contains("mai conteggi inventati") }) {
        "asserzione provenienza onesta mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate399Check OK")
}
