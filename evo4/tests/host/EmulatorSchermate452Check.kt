import it.evoluzione.evo4.ui.prove.*
/** Passo 452 (fronte 6): scenario schermate_chiave esteso all'avviso primario dentro il giro senza cancellazione silenziosa; conteggi invariati. */
fun main() {
    check(EmulatorTestPlan.size == 11) { "scenari attesi 11: ${EmulatorTestPlan.size}" }
    val s = EmulatorTestPlan.first { it.id == "schermate_chiave" }
    check(s.assertions.any { it.contains("452") && it.contains("CANCELLATO IN SILENZIO") && it.contains("il primario presente prima del giro RESTA") && it.contains("mai compagni mostrati senza il loro primario") }) { "asserzione primario del giro senza cancellazione silenziosa (452) mancante" }
    check(EmulatorKeyScreenArtifacts.size == 7 && EmulatorFieldRegressionScenarioIds.size == 3) { "conteggi piano invariati" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorSchermate452Check OK")
}
