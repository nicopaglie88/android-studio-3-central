import it.evoluzione.evo4.ui.prove.*
/** Passo 461 (fronte 6): scenario schermate_chiave esteso ad avviso e candidato di ripresa da un'unica scelta con un unico istante; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("461") && it.contains("UN'UNICA SCELTA") && it.contains("noticeAndCandidateFor") && it.contains("un solo istante") }) { "asserzione avviso e candidato unico istante (461) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate461Check OK")
}
