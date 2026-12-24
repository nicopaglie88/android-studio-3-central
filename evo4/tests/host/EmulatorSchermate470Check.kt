import it.evoluzione.evo4.ui.prove.*
/** Passo 470 (fronte 6): schermate_chiave esteso a dashboard 467, LED/data 468, barra fluttuante 469 e stato fetcher 470; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("467") && it.contains("DASHBOARD") && it.contains("CORPO") }) { "asserzione dashboard (467) mancante" }
    check(s.assertions.any { it.contains("468") && it.contains("SOLO A LED") && it.contains("selettore di data") }) { "asserzione LED/data (468) mancante" }
    check(s.assertions.any { it.contains("469") && it.contains("FLUTTUANTE") && it.contains("scorrevole in orizzontale") }) { "asserzione barra fluttuante (469) mancante" }
    check(s.assertions.any { it.contains("470") && it.contains("ULTIMA LETTURA GREZZI") && it.contains("latestFetchedAtIso") }) { "asserzione stato fetcher (470) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate470Check OK")
}
