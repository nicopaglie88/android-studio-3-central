import it.evoluzione.evo4.ui.prove.*

/** Passo 419 (fronte 6): scenario schermate_chiave esteso alla persistenza della ripresa grezzi tra riavvii; conteggi piano invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("419") && it.contains("sopravvive al riavvio") && it.contains("record persistito") }) { "asserzione persistenza ripresa (419) mancante" }
    check(s.assertions.any { it.contains("419") && it.contains("nessuna ripresa stantia") }) { "asserzione cancellazione record (419) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate419Check OK")
}
