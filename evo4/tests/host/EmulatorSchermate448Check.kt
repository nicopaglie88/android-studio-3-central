import it.evoluzione.evo4.ui.prove.*
/** Passo 448 (fronte 6): scenario schermate_chiave esteso ai compagni avvisi dopo il giro consapevoli dell'origine in-giro; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("448") && it.contains("ORIGINE IN-GIRO") && it.contains("assegnato DENTRO QUESTO GIRO") && it.contains("mai un compagno assegnato in-giro fatto sparire in silenzio") }) { "asserzione compagni in-giro (448) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate448Check OK")
}
