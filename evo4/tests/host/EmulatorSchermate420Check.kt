import it.evoluzione.evo4.ui.prove.*

/** Passo 420 (fronte 6): scenario schermate_chiave esteso a eta' e scadenza del record di ripresa grezzi; conteggi piano invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("420") && it.contains("STANTIO") && it.contains("7 giorni") }) { "asserzione stantio ripresa (420) mancante" }
    check(s.assertions.any { it.contains("420") && it.contains("eta' non nota") }) { "asserzione eta' ignota (420) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate420Check OK")
}
