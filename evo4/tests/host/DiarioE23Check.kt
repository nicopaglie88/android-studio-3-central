import it.evoluzione.evo4.ui.diario.*
import java.io.File

/**
 * Lotti 679+680 — E23 (correzione da collaudo di Nicola sulla 935,
 * 2026-12-27 06:48): «la chat va messa piu' in alto, sopra la barra a
 * scomparsa» + «ed e' sparita la chat».
 * DIAGNOSI (dal codice): il pannello partiva CHIUSO (panelMealCode =
 * null, reso solo dopo un tocco su una riga; secondo tocco = chiusura)
 * e la barra TOTALE non riservava l'inset di navigazione: a barra a
 * scomparsa nascosta, cadeva dietro la pillola di sistema.
 * (1) pannello SEMPRE aperto all'ingresso, ancorato sotto il
 *     riepilogo; pasto iniziale = selezionato o fascia oraria; il
 *     tocco su una riga cambia pasto e non chiude mai;
 * (2) barra TOTALE con navigationBarsPadding e budget che conta
 *     l'inset riservato: intestazione + calorie + 6 righe + pannello
 *     con riquadro + TOTALE tutti in una schermata 360x780 dp.
 */
fun main() {
    fun check(cond: Boolean, msg: String) { if (!cond) throw AssertionError(msg) }

    // (1) pasto iniziale per fascia oraria (giornata di Nicola)
    check(defaultPanelMealForHour(7) == "breakfast", "07:00 = Colazione (prima dell'allenamento)")
    check(defaultPanelMealForHour(10) == "postworkout", "10:00 = Postworkout")
    check(defaultPanelMealForHour(13) == "lunch", "13:00 = Pranzo")
    check(defaultPanelMealForHour(17) == "snack", "17:00 = Spuntino")
    check(defaultPanelMealForHour(20) == "dinner", "20:00 = Cena")
    check(defaultPanelMealForHour(23) == "prenanna", "23:00 = Prenanna")
    check(defaultPanelMealForHour(2) == "prenanna", "02:00 = Prenanna")

    // Il pasto gia' selezionato vince; codici sconosciuti mai inventati.
    check(initialPanelMeal("dinner", 7) == "dinner", "pasto selezionato vince sulla fascia")
    check(initialPanelMeal(null, 7) == "breakfast", "nessun selezionato = fascia oraria")
    check(initialPanelMeal("brunch", 13) == "lunch", "codice sconosciuto = fascia oraria, mai inventato")

    // Il tocco cambia pasto e NON chiude mai il pannello.
    check(panelMealAfterRowTap("lunch", "lunch") == "lunch",
        "tocco sullo stesso pasto: pannello resta aperto su quel pasto")
    check(panelMealAfterRowTap("lunch", "dinner") == "dinner", "tocco su altra riga: cambio pasto")
    check(panelMealAfterRowTap("lunch", "brunch") == "lunch", "codice sconosciuto: nessun cambio")

    // (2) budget con inset riservato: tutto in una schermata.
    check(DIARIO_NAV_INSET_DP > 0, "inset di navigazione riservato dichiarato: $DIARIO_NAV_INSET_DP dp")
    val budgetOpen = diarioOneScreenBudgetDp(panelOpen = true)
    check(budgetOpen <= DIARIO_VIEWPORT_DP,
        "budget E23 con pannello sempre aperto + inset: $budgetOpen <= $DIARIO_VIEWPORT_DP dp")
    println("BUDGET E23: con pannello $budgetOpen dp (inset navigazione $DIARIO_NAV_INSET_DP dp inclusi), viewport $DIARIO_VIEWPORT_DP dp")

    // Struttura della schermata (sorgente).
    val screen = File("app/src/main/java/it/evoluzione/evo4/ui/diario/DiarioScreen.kt").readText()
    check(screen.contains("initialPanelMeal(initialPanelMealType"),
        "il pannello nasce aperto sul pasto iniziale (mai null)")
    check(!screen.contains("panelMealCode == slot.mealType) null"),
        "il toggle di chiusura del pannello e' sparito")
    check(screen.contains("panelMealAfterRowTap(panelMealCode, slot.mealType)"),
        "il tocco sulle righe usa la regola mai-chiudere")
    check(screen.contains(".navigationBarsPadding()"),
        "la barra TOTALE riserva l'inset della pillola di navigazione")
    check(!screen.contains("if (panelMeal != null)"),
        "il pannello non e' piu' condizionato a un pasto nullable")

    val main = File("app/src/main/java/it/evoluzione/evo4/MainActivity.kt").readText()
    check(main.contains("initialPanelMealType = diarioViewModel.selectedMeal()?.mealType"),
        "MainActivity passa il pasto selezionato come pasto iniziale del pannello")

    println("DIARIO E23 679+680 OK — pannello sempre aperto sotto il riepilogo, TOTALE sopra la pillola")
}
