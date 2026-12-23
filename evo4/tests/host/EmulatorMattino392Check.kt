import it.evoluzione.evo4.ui.prove.*

/** Passo 392 (B): scenario analisi_mattino nel piano emulatore + artefatto tra le schermate chiave. */
fun main() {
    check(EmulatorTestPlan.size == 9) { "scenari attesi 9: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "analisi_mattino" }
    check(s.artifactIds == listOf("screenshot_analisi_mattino")) { "artefatto scenario: ${s.artifactIds}" }
    check(s.assertions.any { it.contains("medie di 7 giorni") && it.contains("baseline") }) { "asserzione trend mancante" }
    check(s.assertions.any { it.contains("NON calcolabile") }) { "asserzione NON calcolabile mancante" }
    check(EmulatorKeyScreenArtifacts.contains("screenshot_analisi_mattino")) { "screenshot_analisi_mattino non tra le schermate chiave" }
    check(EmulatorFieldRegressionScenarioIds.size == 3) { "regressioni da campo invariate attese: $EmulatorFieldRegressionScenarioIds" }
    val cov = buildEmulatorPlanCoverage()
    check(cov.complete && cov.detail.contains("7 screenshot") && cov.detail.contains("3 scenari")) { cov.detail }
    val cut = buildEmulatorPlanCoverage(EmulatorTestPlan.filter { it.id != "analisi_mattino" })
    check(!cut.complete && cut.missingArtifacts == listOf("screenshot_analisi_mattino") && cut.missingRegressionScenarios.isEmpty()) { cut.detail }
    println("EmulatorMattino392Check OK")
}
