import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.diario.*

/** Passo 486 (nota verifica remota 2026-12-24 10:26): «rimuovi pasto» solo per pasti con voci. */
fun main() {
    var withItem = createMeal("m1", "2026-12-24", "breakfast")!!
    withItem = addItem(withItem, "Riso basmati", 200.0, "g", 316.0, 8.0, 64.0, 4.0)
    val emptyMeal = createMeal("m2", "2026-12-24", "lunch")!!
    val diary = DayDiary("2026-12-24", listOf(withItem, emptyMeal))
    val slots = buildMealSlots(diary)
    check(slots.size == 6) { "sei slot: ${slots.size}" }
    check(slots[0].canRemoveMeal) { "pasto con voci: rimuovi pasto visibile" }
    check(!slots[1].canRemoveMeal) { "slot senza pasto: niente rimuovi pasto" }
    check(!slots[2].canRemoveMeal) { "pasto esistente ma vuoto: niente rimuovi pasto (guasto 10:26)" }
    check(slots[2].meal != null && slots[2].isEmpty) { "pasto vuoto resta dichiarato nel riepilogo" }
    val emptyDay = buildMealSlots(DayDiary("2026-12-24", emptyList()))
    check(emptyDay.none { it.canRemoveMeal }) { "giornata vuota: nessuna rimozione" }
    println("DiarioRemove486Check OK")
}
