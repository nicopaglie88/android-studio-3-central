import it.evoluzione.evo4.ui.prove.*
/** Passo 432 (fronte 6): scenario schermate_chiave esteso all'avviso di ripresa visibile all'apertura; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("432") && it.contains("AVVISO") && it.contains("APERTURA") }) { "asserzione avviso ripresa all'apertura (432) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate432Check OK")
}
