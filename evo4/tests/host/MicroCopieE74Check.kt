// Lotto 815 (E74 T6-20 micro-copie + T6-22 timestamp ISO, collaudo
// chat 6 su 1031, 2026-12-28): test scritto PRIMA della correzione.
// T6-20: «1 cibi», «1 nuovi alimenti salvati» nelle note di
// salvataggio; «quantita'» con apostrofo nei testi del flusso foto.
// T6-22: banner chiusura seduta con timestamp ISO grezzo UTC.
import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.foodchat.*
import it.evoluzione.evo4.ui.seduta.*

fun main() {
    val food = FoodItemRecord("Skyr", 100.0, "g", 62.0, 11.0, 4.0, 0.2, null, null)
    val oneLine = FoodChatLine("Skyr", 200.0, false, food)
    val one = buildChatMeal("m1", "2026-12-28", "snack", listOf(oneLine))
    check(one.statusText.startsWith("Pasto da chat: 1 cibo ·")) {
        "singolare nella nota di salvataggio: ${one.statusText}" }
    val two = buildChatMeal("m2", "2026-12-28", "snack", listOf(oneLine, oneLine.copy(requestedName = "Avena")))
    check(two.statusText.startsWith("Pasto da chat: 2 cibi ·")) {
        "plurale invariato: ${two.statusText}" }

    // Nuovo alimento salvato: 1 -> «1 nuovo alimento salvato».
    val manual = FoodItemRecord("Nuovo", 100.0, "g", 100.0, 5.0, 10.0, 2.0, null, null)
    val newLine = FoodChatLine("Nuovo", 100.0, false, null, manualPer100 = manual, saveToDb = true)
    val withNew = buildChatMeal("m3", "2026-12-28", "dinner", listOf(newLine))
    check(withNew.statusText.contains("1 nuovo alimento salvato nel database")) {
        "singolare nuovo alimento: ${withNew.statusText}" }

    // Riepilogo analisi: 1 cibo trovato -> forma singolare.
    val parse = parseFoodChat("skyr 200g", listOf(food))
    check(parse.statusText.startsWith("1 cibo")) {
        "riepilogo singolare: ${parse.statusText}" }

    // Testi del flusso foto: «Quantità» con accento, mai «quantita'».
    val proposal = LabelPhotoProposal("Skyr", it.evoluzione.evo4.ui.ocrlabel.LabelNutrients(62.0, 11.0, 4.0, null, 0.2, null, null, null, null))
    check(proposal.proposalText().contains("Quantità")) {
        "proposalText con accento: ${proposal.proposalText()}" }
    check(!proposal.proposalText().contains("quantita'")) { "mai apostrofo: ${proposal.proposalText()}" }
    val photo = ChatPhoto(1, PhotoPhotoKind.LABEL, proposal)
    check(photo.declarationText().contains("Quantità")) {
        "dichiarazione foto con accento: ${photo.declarationText()}" }

    // T6-22: chiusura seduta con orario leggibile Europe/Rome,
    // mai la stringa ISO grezza (05:00:04Z = 06:00 a Roma, CET).
    val session = WorkoutSessionRecord(
        "s1", null, null, "Lunedì - gambe a", "2026-12-28",
        "2026-12-28T04:00:00Z", "2026-12-28T05:00:04.524472Z", SessionStatus.COMPLETED, null,
        listOf(SessionExerciseRecord(0, "Hack squat", null, null,
            listOf(ExerciseSetRecord(0, 8, 100.0, true, null)))))
    val state = buildSeduta(session)
    check(state.closeHint.startsWith("Seduta completata")) { "banner completata: ${state.closeHint}" }
    check(!state.closeHint.contains("2026-12-28T")) { "mai ISO grezzo in facciata: ${state.closeHint}" }
    check(state.closeHint.contains("06:00")) { "orario locale leggibile: ${state.closeHint}" }
    check(fmtClosedAtIT("2026-12-28T05:00:04.524472Z") == "28 dic · 06:00") {
        "formato chiusura: ${fmtClosedAtIT("2026-12-28T05:00:04.524472Z")}" }
    check(fmtClosedAtIT("non-una-data") == null) { "input non ISO: null onesto" }
    check(fmtClosedAtIT(null) == null) { "null: null" }
    println("MicroCopieE74Check OK: accordi singolare/plurale + Quantità + orario chiusura leggibile (T6-20/T6-22)")
}
