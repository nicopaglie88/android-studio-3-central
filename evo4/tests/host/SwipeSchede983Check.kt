import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.scheda.*

/**
 * Verifica host lotto 983 (E122, scheda n. 38): swipe tra le schede
 * allenamento nella vista Schede. Semantica dichiarata nel manifesto
 * 983: ordine = ordine della lista; sinistra = successiva, destra =
 * precedente; ai bordi STOP (nessun giro completo); selezione assente
 * o scheda singola = nessun bersaglio; la mappa del gesto applica la
 * soglia (sotto soglia nessun cambio).
 */
fun main() {
    val t0 = "2026-12-30T14:40:00Z"
    val a = createPlan("plan-a", "Forza A", t0, makeActive = true)!!
    val b = createPlan("plan-b", "Forza B", t0, makeActive = false)!!
    val c = createPlan("plan-c", "Forza C", t0, makeActive = false)!!
    val plans = listOf(a, b, c)

    check(swipePlanTargetId(plans, "plan-b", goNext = true) == "plan-c") { "da B, next deve essere C" }
    check(swipePlanTargetId(plans, "plan-b", goNext = false) == "plan-a") { "da B, prev deve essere A" }
    check(swipePlanTargetId(plans, "plan-a", goNext = true) == "plan-b") { "da A, next deve essere B" }
    check(swipePlanTargetId(plans, "plan-c", goNext = false) == "plan-b") { "da C, prev deve essere B" }
    check(swipePlanTargetId(plans, "plan-a", goNext = false) == null) { "prima scheda: prev = STOP (null)" }
    check(swipePlanTargetId(plans, "plan-c", goNext = true) == null) { "ultima scheda: next = STOP (null)" }
    check(swipePlanTargetId(plans, null, goNext = true) == null) { "selezione assente: null" }
    check(swipePlanTargetId(plans, "id-sconosciuto", goNext = true) == null) { "selezione sconosciuta: null" }
    check(swipePlanTargetId(listOf(a), "plan-a", goNext = true) == null) { "scheda singola: null" }
    check(swipePlanTargetId(emptyList(), "plan-a", goNext = true) == null) { "lista vuota: null" }

    // Mappa del gesto: dx negativo (swipe a sinistra) = successiva.
    check(swipeGoNextForDrag(-200f, 100f) == true) { "swipe sinistra oltre soglia: next" }
    check(swipeGoNextForDrag(200f, 100f) == false) { "swipe destra oltre soglia: prev" }
    check(swipeGoNextForDrag(-50f, 100f) == null) { "sotto soglia (sinistra): nessun cambio" }
    check(swipeGoNextForDrag(50f, 100f) == null) { "sotto soglia (destra): nessun cambio" }
    check(swipeGoNextForDrag(0f, 100f) == null) { "nessun trascinamento: nessun cambio" }

    println("SwipeSchede983Check OK: adiacenze A/B/C in entrambe le direzioni, STOP ai bordi, selezione assente/singola/vuota = null, mappa gesto con soglia (sinistra=next, destra=prev, sotto soglia=null)")
}
