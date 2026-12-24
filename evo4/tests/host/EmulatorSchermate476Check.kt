import it.evoluzione.evo4.ui.prove.*
/** Passo 476 (B): scenario schermate_chiave esteso alla checklist remota in app; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("476") && it.contains("RemoteNoveltiesScreen") }) { "asserzione 476 mancante" }
    check(s.assertions.any { it.contains("475") }) { "asserzioni precedenti perse" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate476Check OK")
}
