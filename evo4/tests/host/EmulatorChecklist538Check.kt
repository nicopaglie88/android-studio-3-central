import it.evoluzione.evo4.ui.prove.*
/** Lotto 538: piano prove emulatore aggiornato alla checklist 784-840 (37 voci, novita' 838/839/840 incluse); copertura completa. */
fun main() {
    val allAssertions = EmulatorTestPlan.flatMap { it.assertions }
    check(allAssertions.any { it.contains("784-840") && it.contains("37 voci") }) { "piano prove aggiornato a 37 voci 784-840" }
    check(allAssertions.any { it.contains("nome scheda dal file PDF") && it.contains("840") }) { "piano prove cita le novita' 838-840" }
    check(allAssertions.none { it.contains("31 voci") }) { "nessun conteggio superato nel piano" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorChecklist538Check OK")
}
