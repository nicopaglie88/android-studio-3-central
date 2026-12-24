import it.evoluzione.evo4.ui.prove.*
/** Passo 475 (B): scenario schermate_chiave esteso alla checklist di verifica remota 475; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("475") && it.contains("RemoteNoveltiesChecklist") }) { "asserzione 475 mancante" }
    check(s.assertions.any { it.contains("474") }) { "asserzioni precedenti perse" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate475Check OK")
}
