import it.evoluzione.evo4.data.model.DayDiary
import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.data.model.FoodMealRecord
import it.evoluzione.evo4.ui.diario.*
import java.io.File

/**
 * Lotti 676+677 — E22 (correzione da collaudo di Nicola sulla 933,
 * 2026-12-27 05:56):
 * (1) righe pasto MOLTO piu' compatte: 48 -> 36 dp dichiarati; budget
 *     verticale: intestazione + riepilogo calorie + 6 righe + pannello
 *     + barra TOTALE in UNA schermata 360x780 dp senza coperture.
 * (2) pasti registrati: apertura del dettaglio SOLO dal tap dedicato
 *     sulla zona destra (valori + «›»); il tap sull'etichetta seleziona
 *     il pasto di inserimento; le voci non sono piu' elencate sotto
 *     ogni riga nella vista principale.
 */
fun main() {
    fun check(cond: Boolean, msg: String) { if (!cond) throw AssertionError(msg) }

    // (1) compattezza misurabile
    check(MEAL_ROW_HEIGHT_DP == 36, "altezza riga E22 = 36 dp (prima: minimo 48): $MEAL_ROW_HEIGHT_DP")
    check(MEAL_ROW_HEIGHT_DP < MEAL_ROW_MIN_TOUCH_DP,
        "E22 supera esplicitamente il minimo 48 dp di E21 su richiesta di Nicola")
    val budgetClosed = diarioOneScreenBudgetDp(panelOpen = false)
    val budgetOpen = diarioOneScreenBudgetDp(panelOpen = true)
    check(budgetClosed <= DIARIO_VIEWPORT_DP, "budget senza pannello $budgetClosed <= $DIARIO_VIEWPORT_DP")
    check(budgetOpen <= DIARIO_VIEWPORT_DP, "budget con pannello $budgetOpen <= $DIARIO_VIEWPORT_DP")
    println("BUDGET E22: senza pannello $budgetClosed dp, con pannello $budgetOpen dp, viewport $DIARIO_VIEWPORT_DP dp")

    // (2) tap dedicato vs selezione
    val item = FoodItemRecord("Yogurt", 200.0, "g", 136.0, 24.8, 7.0, 0.8, null, null)
    val diary = DayDiary("2026-12-27", listOf(
        FoodMealRecord("m1", "2026-12-27", "postworkout", "app", null, "m1", listOf(item))))
    val slots = buildMealSlots(diary)
    val full = slots.first { it.mealType == "postworkout" }
    val empty = slots.first { it.mealType == "lunch" }
    check(mealRowTap(detailZone = true, slot = full) == MealRowTap.DETAIL,
        "zona destra su pasto con voci = DETTAGLIO")
    check(mealRowTap(detailZone = false, slot = full) == MealRowTap.SELECT,
        "etichetta su pasto con voci = SELEZIONE (mai dettaglio)")
    check(mealRowTap(detailZone = true, slot = empty) == MealRowTap.SELECT,
        "zona destra su pasto vuoto = selezione (nessun dettaglio da aprire)")
    check(mealSlotDetailText(full)?.endsWith("›") == true,
        "zona destra con voci mostra totali + indicatore: ${mealSlotDetailText(full)}")
    check(mealSlotDetailText(empty) == null, "pasto vuoto: nessun indicatore dettaglio")

    // Struttura della schermata: voci solo dentro il dettaglio aperto.
    val screen = File("app/src/main/java/it/evoluzione/evo4/ui/diario/DiarioScreen.kt").readText()
    check(screen.contains(".height(MEAL_ROW_HEIGHT_DP.dp)"), "riga pasto ad altezza E22 dichiarata")
    check(!screen.contains("MEAL_ROW_MIN_TOUCH_DP"), "il minimo 48 dp di E21 non governa piu' la riga")
    check(screen.contains("if (detailMealCode == slot.mealType) slot.items.forEachIndexed"),
        "le voci si rendono SOLO nel dettaglio aperto dal tap dedicato")
    check(screen.contains("mealRowTap(true, slot) == MealRowTap.DETAIL"),
        "la zona destra usa la regola del tap dedicato")
    check(screen.contains("mealSlotDetailText(slot)"), "la zona destra mostra l'indicatore dettaglio")

    println("DIARIO E22 676+677 OK — riga 48->36 dp; budget con pannello $budgetOpen/$DIARIO_VIEWPORT_DP dp; " +
        "dettaglio solo da zona destra, selezione dall'etichetta")
}
