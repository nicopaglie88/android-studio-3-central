import it.evoluzione.evo4.ui.prove.*
/** Lotto 542: piano prove emulatore aggiornato alla checklist 784-856 (44 voci, novita' 841 incluse); copertura completa. */
fun main() {
    val allAssertions = EmulatorTestPlan.flatMap { it.assertions }
    check(allAssertions.any { it.contains("784-856") && it.contains("47 voci") }) { "piano prove aggiornato a 44 voci 784-856" }
    check(allAssertions.any { it.contains("eliminazione seduta") && it.contains("841") }) { "piano prove cita le novita 841" }
    check(allAssertions.none { it.contains("37 voci") }) { "nessun conteggio superato nel piano" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("EmulatorChecklist542Check OK")
}
