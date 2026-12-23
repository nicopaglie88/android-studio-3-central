import it.evoluzione.evo4.ui.prove.*

/** Passo 422 (fronte 6): scenario schermate_chiave esteso all'esito della ripresa grezzi dichiarato in Evoluzione; conteggi piano invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("422") && it.contains("ESITO") && it.contains("ripresa grezzi") }) { "asserzione esito ripresa (422) mancante" }
    check(s.assertions.any { it.contains("422") && it.contains("PARZIALE") }) { "asserzione esito parziale (422) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate422Check OK")
}
