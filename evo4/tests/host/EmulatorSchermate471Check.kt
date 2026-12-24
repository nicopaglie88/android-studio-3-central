import it.evoluzione.evo4.ui.prove.*
/** Passo 471 (fronte 6): scenario analisi_mattino aggiornato alla realta' 467+471 — dettaglio in Evoluzione, Home senza paragrafi; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "analisi_mattino" }
    check(s.title.contains("Evoluzione")) { "titolo scenario aggiornato: ${s.title}" }
    check(s.steps.any { it.contains("ANALISI TECNICA") && it.contains("471") }) { "passo card Evoluzione (471) mancante" }
    check(s.assertions.any { it.contains("471") && it.contains("non e' calcolabile") }) { "asserzione senza dati (471) mancante" }
    check(s.assertions.any { it.contains("Home dashboard non contiene i paragrafi") }) { "asserzione Home senza paragrafi mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate471Check OK")
}
