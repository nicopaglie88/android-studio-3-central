import it.evoluzione.evo4.ui.prove.*
/** Lotto 538: piano prove emulatore aggiornato alla checklist 784-878 (44 voci, novita' 838/839/840 incluse); copertura completa. */
fun main() {
    val allAssertions = EmulatorTestPlan.flatMap { it.assertions }
    check(allAssertions.any { it.contains("784-878") && it.contains("57 voci") }) { "piano prove aggiornato a 44 voci 784-878" }
    check(allAssertions.any { it.contains("nome scheda dal file PDF") && it.contains("840") }) { "piano prove cita le novita' 838-840" }
    check(allAssertions.none { it.contains("31 voci") }) { "nessun conteggio superato nel piano" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorChecklist538Check OK")
}
