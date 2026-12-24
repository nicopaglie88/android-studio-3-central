import it.evoluzione.evo4.ui.prove.*
/** Passo 462 (fronte 6): scenario schermate_chiave esteso a tutte le decisioni di ripresa del giro da un unico istante del giro; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("462") && it.contains("UN UNICO ISTANTE DEL GIRO") && it.contains("roundNowEpochMillis") && it.contains("noticeRestoreBundleInRound") }) { "asserzione unico istante del giro (462) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate462Check OK")
}
