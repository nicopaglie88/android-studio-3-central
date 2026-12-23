import it.evoluzione.evo4.ui.prove.*

/** Passo 391 (B): scenario regressione Impostazioni riorganizzate nel piano emulatore. */
fun main() {
    check(EmulatorTestPlan.size == 9) { "scenari attesi 9: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "impostazioni_riorganizzate" }
    check(s.artifactIds == listOf("screenshot_impostazioni")) { "artefatto scenario: ${s.artifactIds}" }
    check(s.assertions.any { it.contains("Altre impostazioni") && it.contains("nessuna voce") }) { "asserzione Altre impostazioni mancante" }
    check(s.assertions.any { it.contains("spezzata") }) { "asserzione parole spezzate mancante" }
    check(EmulatorFieldRegressionScenarioIds.contains("impostazioni_riorganizzate")) { "scenario non in regressione da campo" }
    check(EmulatorKeyScreenArtifacts.contains("screenshot_impostazioni")) { "screenshot_impostazioni non tra le schermate chiave" }
    val cov = buildEmulatorPlanCoverage()
    check(cov.complete) { cov.detail }
    check(cov.detail.contains("7 screenshot") && cov.detail.contains("3 scenari")) { cov.detail }
    val cut = buildEmulatorPlanCoverage(EmulatorTestPlan.filter { it.id != "impostazioni_riorganizzate" })
    check(!cut.complete && cut.missingArtifacts == listOf("screenshot_impostazioni") && cut.missingRegressionScenarios == listOf("impostazioni_riorganizzate")) { cut.detail }
    println("EmulatorImpostazioni391Check OK")
}
