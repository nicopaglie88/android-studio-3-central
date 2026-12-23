import it.evoluzione.evo4.ui.prove.*

/** Passo 404 (B, fronte 6): scenario schermate_chiave esteso all'eta' dichiarata solo da istante reale; conteggi piano invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("404") && it.contains("SOLO con un istante reale registrato") }) {
        "asserzione eta' solo-da-istante (404) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate404Check OK")
}
