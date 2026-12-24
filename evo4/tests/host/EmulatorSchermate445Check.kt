import it.evoluzione.evo4.ui.prove.*
/** Passo 445 (fronte 6): scenario schermate_chiave esteso ai compagni persistiti dopo il giro consapevoli dello slot; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("445") && it.contains("DOPO IL GIRO") && it.contains("allo slot del giro") && it.contains("mai un compagno superato mostrato come attuale") }) { "asserzione compagni dopo il giro (445) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate445Check OK")
}
