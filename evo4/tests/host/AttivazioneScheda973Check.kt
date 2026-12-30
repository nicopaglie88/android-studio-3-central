import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.scheda.*
import java.io.File

/**
 * Lotto 973 (schede n. 31 + n. 34): tap di attivazione scheda in
 * gestione + accesso diretto alla gestione schede in Allenamento.
 * Test scritto PRIMA della correzione (metodo N): rosso sul codice
 * pre-correzione (planTapShouldActivate assente, voce gestione solo
 * annidata), verde dopo.
 */
fun main() {
    val t0 = "2026-12-30T06:00:00Z"
    val t1 = "2026-12-30T06:01:00Z"
    val a = createPlan("plan-a", "Forza A", t0, makeActive = true)!!
    val b = createPlan("plan-b", "Forza B", t0, makeActive = false)!!
    val plans = listOf(a, b)

    // Decisione pura del gesto: tap sull'attiva = solo selezione;
    // tap sulla non attiva = attivazione.
    check(!planTapShouldActivate(a)) { "tap sulla scheda gia' attiva non deve attivare nulla" }
    check(planTapShouldActivate(b)) { "tap sulla scheda non attiva deve attivarla (scheda n. 31)" }

    // Esito end-to-end a livello logico: dopo il tap su B, B e' attiva
    // e A non lo e' piu' — mai due attive insieme.
    val changed = activateOnly(plans, b.id, t1)
    val after = plans.map { p -> changed.firstOrNull { it.id == p.id } ?: p }
    check(after.count { it.isActive } == 1 && after.first { it.isActive }.id == "plan-b") {
        "dopo il tap: unica attiva = B: ${after.map { it.id to it.isActive }}" }
    check(changed.map { it.id }.toSet() == setOf("plan-a", "plan-b")) {
        "activateOnly deve cambiare entrambe (A si disattiva, B si attiva): ${changed.map { it.id }}" }
    // Tap sulla gia' attiva: nessuna scrittura.
    check(activateOnly(after, "plan-b", t1).isEmpty()) { "tap sull'attiva: nessuna scrittura" }

    // Guardie sorgente — gesto e cablaggi.
    val screen = File("app/src/main/java/it/evoluzione/evo4/ui/scheda/PlanEditScreen.kt").readText()
    check(screen.contains("onActivatePlan: (String) -> Unit")) { "PlanEditScreen senza parametro onActivatePlan" }
    check(screen.contains("if (planTapShouldActivate(plan)) onActivatePlan(plan.id)")) {
        "la card scheda non attiva col tap (planTapShouldActivate -> onActivatePlan)" }
    val vm = File("app/src/main/java/it/evoluzione/evo4/ui/scheda/PlanEditViewModel.kt").readText()
    check(vm.contains("fun setActiveById(planId: String)")) { "PlanEditViewModel senza setActiveById" }
    val main = File("app/src/main/java/it/evoluzione/evo4/MainActivity.kt").readText()
    check(main.contains("onActivatePlan = { planEditViewModel.setActiveById(it) }")) {
        "MainActivity non cabla onActivatePlan" }

    // Scheda n. 34: voce gestione DIRETTA in Allenamento (testo nuovo
    // presente una sola volta = spostata, non duplicata) e resa
    // annidata storica assente.
    val all = File("app/src/main/java/it/evoluzione/evo4/ui/allenamento/AllenamentoScreen.kt").readText()
    check(all.split("Gestione schede esercizi ›").size - 1 == 1) {
        "la voce diretta «Gestione schede esercizi ›» deve comparire UNA volta (spostata, non duplicata)" }
    check(!all.contains("Gestione: Schede e esercizi ›")) {
        "la vecchia resa annidata «Gestione: Schede e esercizi ›» deve essere assente (spostamento, lotto 973)" }
    val idxSquares = all.indexOf("ManualSessionType.values().forEach")
    val idxGestione = all.indexOf("Gestione schede esercizi ›")
    val idxTutti = all.indexOf("Tutti gli allenamenti ›")
    check(idxSquares >= 0 && idxGestione > idxSquares && idxGestione < idxTutti) {
        "la gestione diretta deve stare sotto i quadrati e prima di «Tutti gli allenamenti»: squares=$idxSquares gestione=$idxGestione tutti=$idxTutti" }
    println("AttivazioneScheda973Check OK: tap attiva la scheda toccata (unica attiva), gestione schede diretta sotto i quadrati")
}
