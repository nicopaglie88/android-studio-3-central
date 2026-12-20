import it.evoluzione.evo4.data.model.DayDiary
import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.data.model.FoodMealRecord
import it.evoluzione.evo4.ui.home.buildGoalBarState

/**
 * Verifica host barra obiettivo proteine/kcal e residuo in Home
 * (P1-17 reale da mappa checklist R230): residuo con segno dai
 * soli valori dichiarati, valori mancanti conteggiati e totale
 * dichiarato parziale, nessun obiettivo di default inventato,
 * superamento mostrato e mai tagliato, percentuale oltre 100
 * nel testo con frazione grafica ferma a 1.
 */
fun main() {
    fun meal(id: String, vararg items: FoodItemRecord) =
        FoodMealRecord(id, "2026-12-20", "pranzo", "test", null, null, items.toList())

    val full = DayDiary("2026-12-20", listOf(
        meal("m1",
            FoodItemRecord("Pasta", 80.0, "g", 280.0, 10.0, 52.0, 2.0, 3.0, null),
            FoodItemRecord("Pollo", 150.0, "g", 240.0, 45.0, 0.0, 6.0, 0.0, null)),
        meal("m2",
            FoodItemRecord("Yogurt", 150.0, "g", 145.0, 15.0, 6.0, 7.0, null, null)),
    ))
    val s = buildGoalBarState(full, 2000.0, 120.0)
    check(s.mealCount == 2 && s.bothCalculable) { "stato completo: $s" }
    check(s.kcal.consumed == 665.0 && s.kcal.residual == 1335.0 && s.kcal.percent == 33) { "kcal consumate/residuo/percentuale: ${s.kcal}" }
    check(s.protein.consumed == 70.0 && s.protein.residual == 50.0 && s.protein.percent == 58) { "proteine consumate/residuo/percentuale: ${s.protein}" }
    check(s.kcal.barFraction in 0.33f..0.34f && s.protein.barFraction in 0.58f..0.59f) { "frazioni barra: ${s.kcal.barFraction} ${s.protein.barFraction}" }
    check(s.kcal.missingValueItems == 0 && s.protein.missingValueItems == 0) { "nessun valore mancante" }
    check(s.residualLine.contains("mancano 1.335 kcal") && s.residualLine.contains("mancano 50 g")) { "riga residuo Home: ${s.residualLine}" }

    // Valori mancanti: fuori dal totale, conteggiati, totale dichiarato parziale
    val partial = DayDiary("2026-12-20", listOf(
        meal("m3",
            FoodItemRecord("Piatto ignoto", 1.0, "g", null, null, null, null, null, null),
            FoodItemRecord("Riso", 80.0, "g", 290.0, 6.0, 62.0, 1.0, 1.0, null)),
    ))
    val p = buildGoalBarState(partial, 2000.0, 120.0)
    check(p.kcal.consumed == 290.0 && p.kcal.missingValueItems == 1 && p.protein.missingValueItems == 1) { "parziale conteggiato: ${p.kcal}" }
    check(p.kcal.line.contains("totale parziale: 1 voci senza valore dichiarato")) { "parziale dichiarato nel testo: ${p.kcal.line}" }

    // Superamento: residuo negativo mostrato, percentuale oltre 100, barra ferma a 1
    val over = buildGoalBarState(full, 600.0, 60.0)
    check(over.kcal.residual == -65.0 && over.kcal.percent == 111 && over.kcal.barFraction == 1f) { "superamento kcal: ${over.kcal}" }
    check(over.kcal.line.contains("superate di 65 kcal") && over.protein.line.contains("superate di 10 g")) { "superamento dichiarato: ${over.kcal.line} / ${over.protein.line}" }

    // In pari esatto
    val even = buildGoalBarState(full, 665.0, 70.0)
    check(even.kcal.residual == 0.0 && even.kcal.line.contains("in pari") && even.kcal.percent == 100) { "in pari: ${even.kcal}" }

    // Obiettivi assenti o invalidi: nessuna barra, nessun default inventato
    val none = buildGoalBarState(full, null, null)
    check(!none.kcal.calculable && !none.protein.calculable && !none.bothCalculable) { "obiettivi assenti: $none" }
    check(none.kcal.reason!!.contains("nessun valore di default inventato") && none.kcal.consumed == null && none.kcal.barFraction == 0f) { "default mai inventato: ${none.kcal}" }
    check(none.residualLine.contains("non calcolabile")) { "residuo non calcolabile dichiarato: ${none.residualLine}" }
    val invalid = buildGoalBarState(full, 100.0, 5.0)
    check(!invalid.kcal.calculable && invalid.kcal.reason!!.contains("fuori intervallo")) { "kcal fuori intervallo rifiutato: ${invalid.kcal}" }
    check(!invalid.protein.calculable && invalid.protein.reason!!.contains("fuori intervallo")) { "proteine fuori intervallo rifiutate: ${invalid.protein}" }
    val nan = buildGoalBarState(full, Double.NaN, Double.POSITIVE_INFINITY)
    check(!nan.kcal.calculable && !nan.protein.calculable) { "obiettivi non finiti rifiutati" }
    val oneOnly = buildGoalBarState(full, 2000.0, null)
    check(oneOnly.kcal.calculable && !oneOnly.protein.calculable && oneOnly.statusText.contains("Una sola barra")) { "una sola barra dichiarata: ${oneOnly.statusText}" }
    check(oneOnly.residualLine.contains("Calorie") && !oneOnly.residualLine.contains("Proteine 70")) { "residuo solo con la parte calcolabile: ${oneOnly.residualLine}" }

    // Diario vuoto: consumato 0 dichiarato come assenza di pasti, residuo intero
    val empty = buildGoalBarState(DayDiary("2026-12-20", emptyList()), 2000.0, 120.0)
    check(empty.kcal.consumed == 0.0 && empty.kcal.residual == 2000.0 && empty.kcal.percent == 0) { "vuoto onesto: ${empty.kcal}" }
    check(empty.kcal.line.contains("nessun pasto registrato oggi") && empty.residualLine.contains("intero obiettivo")) { "vuoto dichiarato: ${empty.residualLine}" }

    // Valori negativi/non finiti nelle voci: mancanti conteggiati, mai sommati
    val bad = DayDiary("2026-12-20", listOf(
        meal("m4", FoodItemRecord("Strano", 1.0, "g", -50.0, Double.NaN, null, null, null, null)),
    ))
    val b = buildGoalBarState(bad, 2000.0, 120.0)
    check(b.kcal.consumed == 0.0 && b.kcal.missingValueItems == 1 && b.protein.missingValueItems == 1) { "valori invalidi mai sommati: ${b.kcal}" }

    println("GoalBarCheck OK: barra obiettivo kcal/proteine con residuo con segno dai soli valori dichiarati, mancanti conteggiati e parziale dichiarato, nessun obiettivo di default inventato, superamento mostrato con percentuale oltre 100 e barra ferma a 1, vuoto e obiettivi invalidi dichiarati")
}
