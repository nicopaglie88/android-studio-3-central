import it.evoluzione.evo4.ui.prove.*
/** Passo 453 (fronte 6): scenario schermate_chiave esteso ai compagni esito dentro il giro indipendenti dal primario; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("453") && it.contains("INDIPENDENTI DAL PRIMARIO") && it.contains("GIA' PRESENTE") && it.contains("mai compagni tenuti in ostaggio dalla guardia sul primario") }) { "asserzione compagni esito indipendenti dal primario (453) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate453Check OK")
}
