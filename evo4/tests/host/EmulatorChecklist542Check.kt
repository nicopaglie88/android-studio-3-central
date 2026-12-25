import it.evoluzione.evo4.ui.prove.*
/** Lotto 542: piano prove emulatore aggiornato alla checklist 784-841 (40 voci, novita' 841 incluse); copertura completa. */
fun main() {
    val allAssertions = EmulatorTestPlan.flatMap { it.assertions }
    check(allAssertions.any { it.contains("784-841") && it.contains("40 voci") }) { "piano prove aggiornato a 40 voci 784-841" }
    check(allAssertions.any { it.contains("NOV-841-PESO-DIRETTO") && it.contains("eliminazione seduta") }) { "piano prove cita le novita' 841" }
    check(allAssertions.none { it.contains("37 voci") }) { "nessun conteggio superato nel piano" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorChecklist542Check OK")
}
