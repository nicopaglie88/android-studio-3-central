import it.evoluzione.evo4.ui.prove.*
/** Lotto 553: piano prove emulatore aggiornato alla checklist 784-850 (45 voci, novita' 850 inclusa); copertura completa. */
fun main() {
    val allAssertions = EmulatorTestPlan.flatMap { it.assertions }
    check(allAssertions.any { it.contains("784-850") && it.contains("45 voci") }) { "piano prove aggiornato a 45 voci 784-850" }
    check(allAssertions.any { it.contains("NOV-850-ALTEZZA-169") && it.contains("altezza 169") }) { "piano prove cita la novita' 850" }
    check(allAssertions.none { it.contains("44 voci") }) { "nessun conteggio superato nel piano" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorChecklist553Check OK")
}
