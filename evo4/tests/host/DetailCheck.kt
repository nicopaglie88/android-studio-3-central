import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.detail.*

/**
 * Verifica host delle schermate di dettaglio (passo Fase 4, 2026-12-19).
 * Fixture ancorata ai dati REALI già verificati: 2026-12-18 passi 24110,
 * cardio 179, strength 51, sonno 370, peso 82,4, fabbisogno 2270;
 * pranzo reale 2026-12-14 = 472 kcal / 35,9 g proteine (id 3446f8cd…).
 */
fun main() {
    fun snap(date: String, vararg v: Pair<String, Double>) = DaySnapshot.from(
        v.map { DailyValueRecord(it.first, date, it.second, null, "health_connect") }, date)

    val today = snap("2026-12-18",
        "steps" to 24110.0, "cardio_training_min" to 179.0, "strength_training_min" to 51.0,
        "sleep_duration_min" to 370.0, "weight_kg" to 82.4, "total_calories_kcal" to 2270.0)
    val d16 = snap("2026-12-16", "steps" to 18000.0, "cardio_training_min" to 60.0, "total_calories_kcal" to 2100.0)
    val d17 = snap("2026-12-17", "total_calories_kcal" to 2200.0) // niente passi, nessun pasto
    val week = listOf(d16, d17, today)
    fun meal(id: String, date: String, kcal: Double) = FoodMealRecord(id, date, "lunch", "app",
        externalRequestId = null, items = listOf(FoodItemRecord("Voce", null, null, kcal, 0.0, 0.0, 0.0, null, null)))
    val diaries = mapOf(
        "2026-12-16" to DayDiary("2026-12-16", listOf(meal("a", "2026-12-16", 1800.0))),
        "2026-12-17" to DayDiary("2026-12-17", emptyList()),
        "2026-12-18" to DayDiary("2026-12-18", listOf(meal("b", "2026-12-18", 1850.0))),
    )
    val lunch = FoodMealRecord("3446f8cd-f6b6-44f2-9773-e3dea54d12c5", "2026-12-18", "lunch", "chat",
        externalRequestId = null, items = listOf(
            FoodItemRecord("Riso precotto (variante non visibile)", 125.0, "g", 166.0, 3.1, 37.8, 0.2, null, null),
            FoodItemRecord("Albume Esselunga", 200.0, "g", 88.0, 20.4, 1.8, 0.0, null, null),
            FoodItemRecord("Uova intere", 100.0, "g", 128.0, 12.4, null, 8.7, null, null),
            FoodItemRecord("Olio di oliva", 10.0, "g", 90.0, 0.0, 0.0, 10.0, null, null)))
    val diaryToday = DayDiary("2026-12-18", listOf(lunch))
    val weights = listOf("2026-12-11" to 83.0, "2026-12-14" to 82.9, "2026-12-18" to 82.4)
    // Lotto 696 (E45): profilo reale di Nicola per il presunto motore
    val input = DetailInput(today, diaryToday, week, diaries, weights,
        profileHeightCm = 169, profileBirthYear = 1988, profileSex = "M")

    // PASSI: 7 righe, oggi reale con fonte, giorni senza snapshot = N/D (mai 0)
    val passi = buildDetail(DetailKind.PASSI, input)
    check(passi.rows.size == 7) { "passi righe: ${passi.rows.size}" }
    check(passi.header == "Oggi 24.110 passi") { "passi header: ${passi.header}" }
    check(passi.rows[0].value == "24.110" && passi.rows[0].note!!.contains("Fonte Health Connect")) { "passi oggi: ${passi.rows[0]}" }
    check(passi.rows[0].note!!.contains("cardio")) { "passi oggi training: ${passi.rows[0]}" }
    check(passi.rows[1].value == "N/D") { "passi 17/12 senza record passi = N/D: ${passi.rows[1]}" }
    check(passi.rows[3].value == "N/D" && passi.rows[6].value == "N/D") { "passi giorni assenti = N/D: ${passi.rows[3]}" }
    check(DetailKind.fromRoute("passi") == DetailKind.PASSI && DetailKind.fromRoute("allenamento") == null) { "route mapping" }

    // CORPO: pesate desc, variazione sulla precedente, riga sonno
    val corpo = buildDetail(DetailKind.CORPO, input)
    check(corpo.header.startsWith("Ultima pesata 82,4 kg")) { "corpo header: ${corpo.header}" }
    check(corpo.rows[0].value == "82,4 kg" && corpo.rows[0].note!!.contains("-0,5 kg")) { "corpo delta: ${corpo.rows[0]}" }
    check(corpo.rows.any { it.value == "Sonno 6h10" }) { "corpo sonno: ${corpo.rows}" }
    check(corpo.emptyText == null) { "corpo non vuoto" }

    // DIARIO: pasto reale 472 kcal con 4 voci elencate
    val diario = buildDetail(DetailKind.DIARIO, input)
    check(diario.header == "Oggi 472 kcal · 1 pasti") { "diario header: ${diario.header}" }
    check(diario.rows.size == 5) { "diario righe (1 pasto + 4 voci): ${diario.rows.size}" }
    check(diario.rows[0].note!!.contains("P 36g")) { "diario macro: ${diario.rows[0]}" }
    check(diario.rows[1].label.contains("Riso precotto")) { "diario voce: ${diario.rows[1]}" }

    // ANDAMENTO: delta solo giorni con pasti+presunto motore (-300, -420 -> media -360), 17/12 N/D
    // (coi totali delle fixture il motore in ripiego coerente riproduce gli stessi presunti)
    val and = buildDetail(DetailKind.ANDAMENTO, input)
    check(and.header.contains("Delta medio −360 kcal") && and.header.contains("2/7 allenamenti")) { "andamento header: ${and.header}" }
    check(and.rows[0].value == "−420 kcal") { "andamento oggi: ${and.rows[0]}" }
    check(and.rows[1].value == "N/D" && and.rows[1].note!!.contains("non calcolabile")) { "andamento 17/12: ${and.rows[1]}" }
    // Lotto 696 (E45): SENZA profilo il totale Google NON basta piu' come fabbisogno
    val noProfile = buildDetail(DetailKind.ANDAMENTO, DetailInput(today, diaryToday, week, diaries, weights))
    check(noProfile.rows[0].value == "N/D" && noProfile.rows[2].value == "N/D") { "andamento senza profilo = N/D nonostante i totali: ${noProfile.rows}" }

    // Vuoto totale: stati onesti
    val emptySnap = DaySnapshot("2026-12-19", emptyMap())
    val emptyInput = DetailInput(emptySnap, DayDiary("2026-12-19", emptyList()), listOf(emptySnap), emptyMap(), emptyList())
    check(buildDetail(DetailKind.CORPO, emptyInput).emptyText != null) { "corpo vuoto onesto" }
    check(buildDetail(DetailKind.DIARIO, emptyInput).emptyText == "Nessun pasto registrato oggi") { "diario vuoto onesto" }
    check(buildDetail(DetailKind.PASSI, emptyInput).header == "Passi di oggi N/D") { "passi vuoto onesto" }

    println("DetailCheck OK: passi 7 righe con oggi 24.110 Health Connect e N/D onesti, corpo 82,4 kg (-0,5) + sonno 6h10, diario pranzo reale 472 kcal/4 voci, andamento delta medio -360 con 17/12 non calcolabile, vuoti onesti")
}
