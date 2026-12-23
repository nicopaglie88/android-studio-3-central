import it.evoluzione.evo4.ui.prove.*

/** Passo 421 (fronte 6): scenario schermate_chiave esteso all'avviso di ripresa grezzi dichiarato in Evoluzione; conteggi piano invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("421") && it.contains("DICHIARATA") && it.contains("avviso di ripresa") }) { "asserzione avviso ripresa (421) mancante" }
    check(s.assertions.any { it.contains("421") && it.contains("altra finestra") }) { "asserzione scarto dichiarato (421) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate421Check OK")
}
