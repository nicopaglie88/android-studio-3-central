import it.evoluzione.evo4.ui.prove.*

/** Passo 390 (A): copertura del piano emulatore — screenshot schermate chiave + scenari regressione da campo. */
fun main() {
    check(EmulatorTestPlan.size == 10) { "scenari attesi 10: ${EmulatorTestPlan.size}" }
    val cov = buildEmulatorPlanCoverage()
    check(cov.complete && cov.missingArtifacts.isEmpty() && cov.missingRegressionScenarios.isEmpty()) { cov.detail }
    check(cov.detail.contains("non esecuzione")) { cov.detail }
    val nav = EmulatorTestPlan.first { it.id == "etichette_barra" }
    check(nav.assertions.any { it.contains("UNA riga sola") } && nav.artifactIds == listOf("screenshot_navbar")) { "scenario etichette incompleto" }
    val ver = EmulatorTestPlan.first { it.id == "versione_visibile" }
    check(ver.assertions.any { it.contains("EVO4-") }) { "scenario versione senza release reale" }
    // Piano mutilato: i mancanti sono NOMINATI, mai presunti coperti.
    val cut = buildEmulatorPlanCoverage(EmulatorTestPlan.filter { it.id == "install_over" || it.id == "avvio" })
    check(!cut.complete && cut.missingRegressionScenarios == listOf("etichette_barra", "versione_visibile", "impostazioni_riorganizzate")) { cut.detail }
    check(cut.missingArtifacts.contains("screenshot_diario") && !cut.missingArtifacts.contains("screenshot_oggi")) { cut.detail }
    println("EmulatorCoverage390Check OK")
}
