import it.evoluzione.evo4.ui.prove.*
/** Passo 451 (fronte 6): scenario schermate_chiave esteso al fascio avvisi del giro storico senza flag breve; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("451") && it.contains("FLAG DEL CUSTODE BREVE") && it.contains("identico con flag breve vero o falso") && it.contains("mai un flag calcolato e ignorato") }) { "asserzione fascio giro storico senza flag breve (451) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate451Check OK")
}
