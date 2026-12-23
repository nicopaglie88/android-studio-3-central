import it.evoluzione.evo4.ui.prove.*

/** Passo 402 (B, fronte 6): scenario schermate_chiave esteso all'ambito dichiarato dei testi fallimenti dopo ripristino; conteggi piano invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("storico persistito (sessione corrente e sessioni precedenti)") && it.contains("402") }) {
        "asserzione ambito ripristinato mancante" }
    check(s.assertions.any { it.contains("in questa sessione") && it.contains("sessione corrente dichiara") }) {
        "asserzione ambito di sessione mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate402Check OK")
}
