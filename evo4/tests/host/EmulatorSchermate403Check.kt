import it.evoluzione.evo4.ui.prove.*

/** Passo 403 (B, fronte 6): scenario schermate_chiave esteso alla provenienza solo da ripristino reale; conteggi piano invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("403") && it.contains("SOLO con uno storico davvero ripristinato") }) {
        "asserzione provenienza solo-ripristino (403) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate403Check OK")
}
