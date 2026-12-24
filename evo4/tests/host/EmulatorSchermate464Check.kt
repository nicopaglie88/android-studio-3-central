import it.evoluzione.evo4.ui.prove.*
/** Passo 464 (fronte 6): scenario schermate_chiave esteso ai ripristini all'apertura con lo stesso istante unico dell'apertura; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("464") && it.contains("LO STESSO ISTANTE UNICO DELL'APERTURA") && it.contains("ensureRawResumeOutcomeRestoredAtOpen") && it.contains("ensureRawResumeNoticeRestoredAtOpen") && it.contains("outcomeBundleAtOpen") && it.contains("noticeBundleAtOpen") }) { "asserzione ripristini apertura unico istante (464) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate464Check OK")
}
