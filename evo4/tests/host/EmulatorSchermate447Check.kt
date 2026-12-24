import it.evoluzione.evo4.ui.prove.*
/** Passo 447 (fronte 6): scenario schermate_chiave esteso all'avviso primario dopo il giro consapevole dello slot (cross-slot non azzerato); conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("447") && it.contains("segue lo slot del giro") && it.contains("RIPIEGO CROSS-SLOT") && it.contains("mai un avviso cross-slot fatto sparire in silenzio") }) { "asserzione avviso primario slot (447) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate447Check OK")
}
