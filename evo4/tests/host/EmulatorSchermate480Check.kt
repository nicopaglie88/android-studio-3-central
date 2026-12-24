import it.evoluzione.evo4.ui.prove.*
/** Passo 480: scenario schermate_chiave esteso alla riga Aggiorna in Home e alla checklist 797; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("480") && it.contains("AGGIORNA") && it.contains("HomeRefreshBarLogic") }) { "asserzione 480 riga Aggiorna mancante" }
    check(s.assertions.any { it.contains("480") && it.contains("797") }) { "asserzione 480 checklist 797 mancante" }
    check(s.assertions.any { it.contains("479") }) { "asserzioni precedenti perse" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate480Check OK")
}
