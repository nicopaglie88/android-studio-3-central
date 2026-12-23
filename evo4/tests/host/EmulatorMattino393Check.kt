import it.evoluzione.evo4.ui.prove.*

/** Passo 393 (B): scenario analisi_mattino esteso al trend FC a riposo; conteggi piano invariati. */
fun main() {
    check(EmulatorTestPlan.size == 9) { "scenari attesi 9: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "analisi_mattino" }
    check(s.artifactIds == listOf("screenshot_analisi_mattino")) { "artefatto scenario: ${s.artifactIds}" }
    check(s.steps.any { it.contains("trend FC a riposo") }) { "passo FC a riposo mancante" }
    check(s.assertions.any { it.contains("FC a riposo") && it.contains("medie di 7 giorni") && it.contains("baseline") }) { "asserzione trend FC mancante" }
    check(s.assertions.any { it.contains("NON calcolabile") }) { "asserzione NON calcolabile mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7) { "schermate chiave attese 7: ${EmulatorKeyScreenArtifacts.size}" }
    check(EmulatorFieldRegressionScenarioIds.size == 3) { "regressioni da campo attese 3: ${EmulatorFieldRegressionScenarioIds.size}" }
    val cov = buildEmulatorPlanCoverage()
    check(cov.complete && cov.detail.contains("7 screenshot") && cov.detail.contains("3 scenari")) { cov.detail }
    println("EmulatorMattino393Check OK")
}
