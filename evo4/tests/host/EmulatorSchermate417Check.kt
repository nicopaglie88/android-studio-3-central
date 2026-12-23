import it.evoluzione.evo4.ui.prove.*

/** Passo 417 (fronte 6): scenario schermate_chiave esteso alla ripresa grezzi; conteggi piano invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("417") && it.contains("RIPRENDE dalla pagina del fallimento") }) { "asserzione ripresa (417) mancante" }
    check(s.assertions.any { it.contains("417") && it.contains("nessuna ripresa") && it.contains("pagine assolute") }) { "asserzione ripresa onesta (417) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate417Check OK")
}
