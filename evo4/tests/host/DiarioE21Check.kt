import it.evoluzione.evo4.data.model.DayDiary
import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.data.model.FoodMealRecord
import it.evoluzione.evo4.ui.diario.*
import it.evoluzione.evo4.ui.foodchat.*
import java.io.File

/**
 * Lotti 671+672 — E21 RIDISEGNO DIARIO (Nicola 2026-12-27 05:20):
 * (1) RIEPILOGO PASTI = scelta del pasto, sotto «Oggi» e riepilogo
 *     calorie consumate/obiettivo; righe strette, tocco >= 48 dp.
 * (2) Riquadro stile Muse: «+» con i tre ingressi, campo, microfono,
 *     freccia attiva solo con contenuto; «Analizza» assorbito.
 * (3) Campo cresce fino a CHAT_INPUT_MAX_LINES, poi scorre dentro.
 * (4) Anteprime rimovibili prima dell'invio.
 */
fun main() {
    fun check(cond: Boolean, msg: String) { if (!cond) throw AssertionError(msg) }

    // (1) formato consumate/obiettivo
    check(calorieGoalText(0.0, 2203.0) == "0 di 2.203 kcal", "obiettivo: ${calorieGoalText(0.0, 2203.0)}")
    check(calorieGoalText(136.0, 2203.0) == "136 di 2.203 kcal", "consumate/obiettivo")
    check(calorieGoalText(136.0, null) == "136 kcal", "senza fabbisogno: solo consumate, mai inventato")
    check(calorieGoalText(136.0, 0.0) == "136 kcal", "obiettivo zero = assente onesto")
    // E22 (Nicola 2026-12-27 05:56) ha SUPERATO il minimo 48 dp di E21:
    // l'altezza riga vigente e' MEAL_ROW_HEIGHT_DP (36, vedi DiarioE22Check).
    check(MEAL_ROW_HEIGHT_DP == 36, "altezza riga vigente E22 = 36 dp: $MEAL_ROW_HEIGHT_DP")
    check(MEAL_ROW_VERTICAL_PADDING_DP <= 4, "righe strette: padding verticale $MEAL_ROW_VERTICAL_PADDING_DP")

    val item = FoodItemRecord("Yogurt", 200.0, "g", 136.0, 24.8, 7.0, 0.8, null, null)
    val diary = DayDiary("2026-12-27", listOf(
        FoodMealRecord("m1", "2026-12-27", "postworkout", "app", null, "m1", listOf(item))))
    val st = buildDiario("2026-12-27", diary, 2203.0)
    check(st.calorieGoalText == "136 di 2.203 kcal", "stato Diario porta consumate/obiettivo: ${st.calorieGoalText}")
    check(buildDiario("2026-12-27", diary, null).calorieGoalText == "136 kcal", "stato senza fabbisogno onesto")

    val diario = File("app/src/main/java/it/evoluzione/evo4/ui/diario/DiarioScreen.kt").readText()
    // Lotto 728 (E40-c): testa in UNA riga «Oggi · consumate/obiettivo»
    // ed etichetta «RIEPILOGO PASTI» rimossa (righe auto-evidenti);
    // il riepilogo-scelta resta subito sotto la testa, pannello sotto.
    val idxGoal = diario.indexOf("state.calorieGoalText")
    val idxSummary = diario.indexOf("state.summary.forEach")
    val idxPanel = diario.indexOf("PANNELLO UNICO DI INSERIMENTO")
    check(idxGoal in 0 until idxSummary, "riepilogo calorie sopra il riepilogo pasti")
    check(idxSummary in 0 until idxPanel, "riepilogo-scelta SUBITO sotto «Oggi», pannello sotto il riepilogo")
    check(!diario.contains("\"RIEPILOGO PASTI\""), "etichetta riepilogo pasti rimossa (E40-c)")
    check(diario.contains("\"Oggi · ${'$'}{state.calorieGoalText}\""), "testa Diario in una riga sola (E40-c)")
    check(diario.contains("MEAL_ROW_HEIGHT_DP.dp"), "righe pasto con altezza dichiarata (E22)")
    check(diario.contains("if (panelMealCode == slot.mealType) EvoTokens.SurfaceAlt"),
        "la riga del pasto scelto e' evidenziata")

    // (2)+(3) riquadro: invio, «+», crescita limitata
    check(!chatSendEnabled("", 0), "invio spento senza contenuto")
    check(!chatSendEnabled("   ", 0), "invio spento con solo spazi")
    check(chatSendEnabled("200g yogurt", 0), "invio acceso col testo")
    check(chatSendEnabled("", 1), "invio acceso con una foto in anteprima")
    check(CHAT_INPUT_MAX_LINES in 3..6, "massimo righe dichiarato: $CHAT_INPUT_MAX_LINES")
    check(CHAT_PLUS_MENU.map { it.first } == listOf("Fotocamera", "Galleria", "Codice a barre"),
        "sotto il «+» i tre ingressi conservati: ${CHAT_PLUS_MENU.map { it.first }}")
    check(CHAT_PLUS_MENU.map { it.second } == listOf(
        ChatInputAction.CAMERA_CAPTURE, ChatInputAction.PHOTO_PICKER, ChatInputAction.BARCODE_SCAN),
        "azioni del «+» = gli ingressi di sempre")

    // (4) anteprime rimovibili
    check(pendingPhotoLabel(0) == "Foto 1 in attesa" && pendingPhotoLabel(1) == "Foto 2 in attesa",
        "etichette anteprime numerate")
    check(removePendingPhoto(listOf("a", "b", "c"), 1) == listOf("a", "c"), "rimozione anteprima centrale")
    check(removePendingPhoto(listOf("a"), 5) == listOf("a"), "rimozione fuori range = nessuna rimozione")
    check(removePendingPhoto(listOf("a"), -1) == listOf("a"), "rimozione negativa = nessuna rimozione")

    val card = File("app/src/main/java/it/evoluzione/evo4/ui/foodchat/FoodChatScreen.kt").readText()
    check(card.contains("RoundedCornerShape(24.dp)"), "riquadro a pillola arrotondata")
    check(card.contains("Icons.Filled.Add"), "tasto «+» nel riquadro")
    check(card.contains("Icons.Filled.ArrowUpward"), "freccia di invio nel riquadro")
    check(card.contains("maxLines = CHAT_INPUT_MAX_LINES"), "campo limitato: oltre il massimo scorre dentro")
    check(card.contains("chatSendEnabled(text, pendingPhotos.size)"), "freccia attiva solo con contenuto")
    check(!card.contains("CHAT_ANALYZE_SPEC.label"), "«Analizza» assorbito dall'invio: non reso piu'")
    check(card.contains("pendingPhotoLabel(index)") && card.contains("\"✕\""),
        "anteprime con etichetta e ✕ di rimozione")
    check(card.contains("photos.forEach { handleOcrImage(it) }"),
        "all'invio le foto entrano nel percorso di analisi (messaggi in chat)")
    check(!card.contains("\"Come ieri\""), "chip «Come ieri» assente (682/E26, richiesta di Nicola)")
    check(card.contains("\"Database e fonti ›\""), "fonti chiuse in fondo conservate")

    println("DIARIO E21 671+672 OK — riepilogo-scelta sotto «Oggi» con consumate/obiettivo; " +
        "riquadro pillola («+», max $CHAT_INPUT_MAX_LINES righe, freccia condizionata, anteprime ✕); tocchi: " +
        DIARIO_TAP_FLOWS.joinToString("; ") { "${it.name} ${it.beforeCount}->${it.afterCount}" })
}
