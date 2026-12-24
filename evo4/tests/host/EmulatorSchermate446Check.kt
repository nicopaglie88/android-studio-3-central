import it.evoluzione.evo4.ui.prove.*
/** Passo 446 (fronte 6): scenario schermate_chiave esteso all'avviso primario dopo il giro superato dall'esito del giro; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("446") && it.contains("DOPO IL GIRO") && it.contains("superato dall'esito del giro") && it.contains("mai un avviso pre-giro mostrato come attuale") }) { "asserzione avviso primario dopo il giro (446) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate446Check OK")
}
