import it.evoluzione.evo4.ui.prove.*
/** Passo 426 (fronte 6): scenario schermate_chiave esteso all'eta' dichiarata dell'esito ripresa; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("426") && it.contains("ETA'") && it.contains("esito salvato") }) { "asserzione eta' esito (426) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate426Check OK")
}
