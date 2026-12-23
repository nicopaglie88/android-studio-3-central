import it.evoluzione.evo4.ui.prove.*

/** Passo 415 (fronte 6): scenario schermate_chiave esteso a ritentativi grezzi e stato fetcher onesto; conteggi piano invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("415") && it.contains("ritenta") && it.contains("3 tentativi") }) { "asserzione ritentativi grezzi (415) mancante" }
    check(s.assertions.any { it.contains("415") && it.contains("403") && it.contains("mai ritentato") }) { "asserzione mai ritentati 403/404 (415) mancante" }
    check(s.assertions.any { it.contains("415") && it.contains("intervento di Nicola") && it.contains("verificati") }) { "asserzione stato fetcher onesto (415) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate415Check OK")
}
