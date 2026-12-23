import it.evoluzione.evo4.ui.prove.*

/** Passo 398 (B, fronte 6): scenario widget esteso alla riga «Mattino» del passo 397; conteggi piano invariati. */
fun main() {
    check(EmulatorTestPlan.size == 10) { "scenari attesi 10: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "widget" }
    check(s.artifactIds == listOf("appwidget_dump")) { "artefatto scenario widget: ${s.artifactIds}" }
    check(s.steps.any { it.contains("Mattino") && it.contains("397") }) { "passo riga Mattino mancante" }
    check(s.assertions.any { it.contains("Mattino") && it.contains("DATI_INSUFFICIENTI") && it.contains("mai un verdetto inventato") }) {
        "asserzione Mattino onesta mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorWidget398Check OK")
}
