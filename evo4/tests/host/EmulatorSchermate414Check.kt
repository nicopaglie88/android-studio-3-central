import it.evoluzione.evo4.ui.prove.*

/** Passo 414 (B, fronte 6): scenario schermate_chiave esteso al rinnovo nel giro grezzi; conteggi piano invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("414") && it.contains("giro grezzi") && it.contains("401") }) { "asserzione rinnovo nel giro grezzi (414) mancante" }
    check(s.assertions.any { it.contains("414") && it.contains("mai un secondo rinnovo") }) { "asserzione un solo rinnovo nel giro (414) mancante" }
    check(s.assertions.any { it.contains("414") && it.contains("403") }) { "asserzione 403 nel giro senza rinnovo (414) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate414Check OK")
}
