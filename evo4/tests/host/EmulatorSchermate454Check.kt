import it.evoluzione.evo4.ui.prove.*
/** Passo 454 (fronte 6): scenario schermate_chiave esteso ai compagni avviso all'apertura indipendenti dal primario; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("454") && it.contains("INDIPENDENTI DAL PRIMARIO") && it.contains("GIA' PRESENTE") && it.contains("mai compagni tenuti in ostaggio dalla guardia sul primario") }) { "asserzione compagni avviso apertura indipendenti dal primario (454) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate454Check OK")
}
