import it.evoluzione.evo4.ui.prove.*

/** Passo 400 (B, fronte 6): nuovo scenario ocr_import nel piano emulatore; conteggi schermate chiave/regressioni invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 10: ${EmulatorTestPlan.size}" }
    check(EmulatorTestPlan.map { it.id }.distinct().size == 11) { "id scenari duplicati" }
    val s = EmulatorTestPlan.first { it.id == "ocr_import" }
    check(s.steps.any { it.contains("importare la scheda") }) { "passo import mancante" }
    check(s.assertions.any { it.contains("Revisione") || it.contains("revisione") }) { "asserzione revisione mancante" }
    check(s.assertions.any { it.contains("passo 400") && it.contains("nome") }) { "asserzione anti-doppione mancante" }
    check(s.assertions.any { it.contains("NON consuma") }) { "asserzione rifiuto non consuma mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorOcr400Check OK")
}
