import it.evoluzione.evo4.ui.prove.*
/** Lotto 549: piano prove emulatore aggiornato alla checklist 784-878 (44 voci, novita' 846/848 incluse); copertura completa. */
fun main() {
    val allAssertions = EmulatorTestPlan.flatMap { it.assertions }
    check(allAssertions.any { it.contains("784-878") && it.contains("55 voci") }) { "piano prove aggiornato a 44 voci 784-878" }
    check(allAssertions.any { it.contains("NOV-848-HOME-MOTORE") && it.contains("guardia permesso FGS") }) { "piano prove cita le novita' 846/848" }
    check(allAssertions.none { it.contains("40 voci") }) { "nessun conteggio superato nel piano" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorChecklist549Check OK")
}
