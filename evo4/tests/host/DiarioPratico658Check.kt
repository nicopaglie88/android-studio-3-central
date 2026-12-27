import it.evoluzione.evo4.data.model.DayDiary
import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.data.model.FoodMealRecord
import it.evoluzione.evo4.ui.diario.*
import java.io.File

/**
 * Lotto 658+659 — PACCHETTO DIARIO PRATICO (Nicola 2026-12-26 22:34):
 * (a) MISURA tocchi: i 4 flussi veri (testo, foto, barcode, come ieri)
 *     devono ACCORCIARSI, con i conteggi attesi esatti;
 * (b) vista compatta: riga pasto vuota = solo «—» a destra, totali sulla
 *     riga pasto, riga alimento = nome+quantita' a sinistra e kcal a destra;
 * (c) lotto 682 (E26): chip «Come ieri» ASSENTE da UI e cablaggi —
 *     resta solo la forma scritta (coperta da ComeIeri613Check);
 * (d) sorgenti: niente biforcazioni nel Diario (niente «Aggiungi pasto»,
 *     «Opzione 1/2», tripla metodi), pannello con barcode sulla riga e
 *     UN «Salva» nella card.
 */
fun main() {
    fun check(cond: Boolean, msg: String) { if (!cond) throw AssertionError(msg) }

    // (a) misura tocchi prima/dopo (aggiornata dai lotti 661+662:
    // fotocamera e voce ripristinati e misurati — vedi DiarioPanel661Check)
    check(DIARIO_TAP_FLOWS.size == 6, "i flussi misurati sono 6")
    // Aggiornato E21 (lotto 671): "prima" = flussi 927, "dopo" = E21.
    // Testo/come-ieri/voce invariati; foto/fotocamera/barcode +1 per
    // «+» e anteprima (scelta di Nicola, dichiarata in DiarioLogic).
    // Lotto 682: «come ieri» dopo = forma scritta (riga + testo + invio
    // + Salva = 4); il «prima» resta il flusso col chip (3).
    val expected = mapOf("testo" to (4 to 4), "foto" to (4 to 6), "barcode" to (2 to 3), "come ieri" to (3 to 4),
        "fotocamera" to (4 to 6), "voce" to (5 to 5))
    for (f in DIARIO_TAP_FLOWS) {
        val (b, a) = expected.getValue(f.name)
        check(f.beforeCount == b, "flusso ${f.name}: prima atteso $b, trovato ${f.beforeCount}")
        check(f.afterCount == a, "flusso ${f.name}: dopo atteso $a, trovato ${f.afterCount}")
    }

    // (b) vista compatta sui dati veri della fixture (vasetto Müller)
    fun item(name: String, qty: Double?, unit: String?, kcal: Double?) = FoodItemRecord(
        foodName = name, quantity = qty, quantityUnit = unit, caloriesKcal = kcal,
        proteinG = 24.8, carbohydrateG = 7.0, fatG = 0.8, fiberG = null, brand = null)
    val diary = DayDiary("2026-12-26", listOf(
        FoodMealRecord("m1", "2026-12-26", "breakfast", "app", null, "m1",
            listOf(item("Yogurt Müller Maracuja", 200.0, "g", 136.0)))))
    val slots = buildMealSlots(diary)
    val breakfast = slots.first { it.mealType == "breakfast" }
    val lunch = slots.first { it.mealType == "lunch" }
    check(!breakfast.isEmpty && mealSlotRightText(breakfast) == breakfast.totalsText,
        "pasto pieno: i totali stanno sulla riga del pasto")
    check(mealSlotRightText(breakfast).startsWith("136 kcal"), "totale riga colazione = 136 kcal: ${mealSlotRightText(breakfast)}")
    check(lunch.isEmpty && mealSlotRightText(lunch) == "—", "pasto vuoto = una riga sola (solo «—» a destra)")
    val first = breakfast.items.first()
    check(itemRowLeftText(first) == "Yogurt Müller Maracuja · 200,0 g", "riga alimento sinistra: ${itemRowLeftText(first)}")
    check(itemRowKcalText(first) == "136 kcal", "riga alimento destra: ${itemRowKcalText(first)}")
    check(itemRowKcalText(item("Acqua", null, null, null)) == "kcal N/D", "kcal assenti = N/D onesto a destra")

    // (c) lotto 682 (E26): la funzione che accendeva la chip non esiste
    // piu' e nessuno stato porta i tipi pasto di ieri per la UI.
    val diarioLogicSrc = File("app/src/main/java/it/evoluzione/evo4/ui/diario/DiarioLogic.kt").readText()
    check(!diarioLogicSrc.contains("yesterdayMealTypes"), "DiarioLogic: plumbing chip «Come ieri» rimosso (682)")
    check(!diarioLogicSrc.contains("yesterdayMealTypesWithItems"), "DiarioLogic: funzione chip rimossa (682)")

    // (d) sorgenti: le biforcazioni non esistono piu'
    val diario = File("app/src/main/java/it/evoluzione/evo4/ui/diario/DiarioScreen.kt").readText()
    for (gone in listOf("\"＋ Aggiungi pasto\"", "Opzione 1 · Chat", "Opzione 2 · Lista pasti", "listMethod", "ManualItemForm", "Nessuna voce")) {
        check(!diario.contains(gone), "DiarioScreen non deve contenere «$gone»")
    }
    check(diario.contains("panelMealCode"), "DiarioScreen: la riga pasto apre il pannello (panelMealCode)")
    check(diario.contains("bottomBar"), "DiarioScreen: TOTALE GIORNATA sempre visibile (bottomBar)")
    check(diario.contains("Elimina voce"), "DiarioScreen: elimina dentro la correzione")
    check(!diario.contains("comeIeriAvailable") && !diario.contains("onComeIeri"),
        "DiarioScreen: chip «Come ieri» NON cablata (682, richiesta di Nicola)")
    val card = File("app/src/main/java/it/evoluzione/evo4/ui/foodchat/FoodChatScreen.kt").readText()
    check(card.contains("QrCodeScanner"), "card: barcode sotto il «+» del riquadro (E21)")
    check(!card.contains("\"Come ieri\"") && !card.contains("comeIeriAvailable") && !card.contains("onComeIeri"),
        "card: chip «Come ieri» ASSENTE (682, richiesta di Nicola)")
    check(card.contains("Text(\"Salva\""), "card: UN tasto «Salva»")
    check(!card.contains("Salva pasto nel diario"), "card: via la vecchia scritta di salvataggio")
    // Lotto 662 (correzioni sulla 924): fotocamera e microfono sono
    // TORNATI sulla riga per volere di Nicola — l'asserzione 658 che
    // li voleva assenti e' superata dalla sua correzione del 23:02.
    check(card.contains("PhotoCamera") && card.contains("Icons.Filled.Mic"),
        "card: fotocamera (sotto «+») e microfono (nel riquadro) presenti (E21)")

    println("DIARIO PRATICO 658+659 OK — tocchi: " +
        DIARIO_TAP_FLOWS.joinToString("; ") { "${it.name} ${it.beforeCount}->${it.afterCount}" })
}
