import it.evoluzione.evo4.ui.prove.*
/** Passo 465 (fronte 6): scenario schermate_chiave esteso al fascio testi fallimenti all'apertura con lo stesso istante unico dell'apertura; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("465") && it.contains("LO STESSO ISTANTE UNICO DELL'APERTURA") && it.contains("failureTextsFresh") && it.contains("openNowEpochMillis") && it.contains("ensureRawResumeOutcomeRestoredAtOpen") && it.contains("ensureRawResumeNoticeRestoredAtOpen") }) { "asserzione fascio fallimenti apertura unico istante (465) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate465Check OK")
}
