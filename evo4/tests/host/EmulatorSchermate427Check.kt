import it.evoluzione.evo4.ui.prove.*
/** Passo 427 (fronte 6): scenario schermate_chiave esteso alla scadenza della cronologia fallimenti; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("427") && it.contains("SCADENZA") && it.contains("STANTIA") }) { "asserzione scadenza fallimenti (427) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate427Check OK")
}
