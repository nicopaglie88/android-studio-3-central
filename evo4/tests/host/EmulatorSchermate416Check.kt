import it.evoluzione.evo4.ui.prove.*

/** Passo 416 (fronte 6): scenario schermate_chiave esteso al progresso parziale grezzi; conteggi piano invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("416") && it.contains("PARZIALE") && it.contains("conserva il progresso") }) { "asserzione parziale (416) mancante" }
    check(s.assertions.any { it.contains("416") && it.contains("prima pagina") && it.contains("senza duplicati") }) { "asserzione prima pagina/idempotenza (416) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate416Check OK")
}
