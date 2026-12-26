import it.evoluzione.evo4.ui.prove.RemoteNoveltiesChecklist
import it.evoluzione.evo4.ui.prove.buildRemoteNoveltiesState
import it.evoluzione.evo4.ui.prove.EmulatorTestPlan
import java.io.File

/** Lotto 609: Schede G1/G2 + checklist verifica remota a 62 voci (NOV-885/886). */
fun main() {
    val src = File("app/src/main/java/it/evoluzione/evo4/ui/scheda/PlanEditScreen.kt").readText()
    // G1: testo esercizio con peso, «rimuovi» su una riga sola.
    check(src.contains("modifier = Modifier.weight(1f)")) { "G1: testo esercizio con peso nella riga" }
    val rimuovi = src.lines().filter { it.contains("\"rimuovi\"") }
    check(rimuovi.size == 1 && src.contains("maxLines = 1, softWrap = false")) { "G1: rimuovi singolo a una riga" }
    // G2: «Elimina scheda» reso UNA sola volta (card in lista, lotto 540).
    val renders = src.lines().count { it.contains("Text(\"Elimina scheda\"") }
    check(renders == 1) { "G2: Elimina scheda reso una sola volta: $renders" }
    check(src.contains("onDeletePlanById")) { "G2: resta la via in lista con conferma" }

    // Checklist: 62 voci, le due nuove in coda e NON verificate.
    check(RemoteNoveltiesChecklist.size == 62) { "voci attese 62: ${RemoteNoveltiesChecklist.size}" }
    val ids = RemoteNoveltiesChecklist.map { it.itemId }
    check(ids.takeLast(2) == listOf("NOV-885-ALLENAMENTO-PALESTRA", "NOV-886-SEDUTA-PALESTRA")) {
        "nuove voci in coda: ${ids.takeLast(2)}" }
    val st = buildRemoteNoveltiesState(listOf("NOV-876-DASHBOARD-DINAMICA"))
    check(st.verifiedCount == 1 && st.statusText.contains("1/62")) { "nuove voci mai verificate per estensione: ${st.statusText}" }
    val allAssertions = EmulatorTestPlan.flatMap { it.assertions }
    check(allAssertions.any { it.contains("62 voci") && it.contains("NOV-885-ALLENAMENTO-PALESTRA") }) { "piano prove a 62 voci con NOV-885" }
    check(allAssertions.any { it.contains("NOV-886-SEDUTA-PALESTRA") }) { "piano prove cita NOV-886" }
    println("GymSchede609Check OK")
}
