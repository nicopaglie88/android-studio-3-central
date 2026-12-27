import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.backup.*

/**
 * Lotto 690 (gate E37, anticipo B3/E38): export pasti SOLO-LOCALI verificato.
 * Forme reali: pasto server (ext nullo), pasto server fuso (ext diverso
 * dall'id server), pasto creato in app da chat e da Diario (ext = id client).
 * Il caso decisivo: pasto locale in un giorno SENZA snapshot daily — prima
 * del lotto restava fuori dall'export pur esistendo in Room.
 */
fun main() {
    fun item(name: String, kcal: Double) =
        FoodItemRecord(name, 200.0, "g", kcal, 10.0, 5.0, 2.0, null, null)

    // Server, storico: externalRequestId nullo (29/38 pasti reali sono cosi').
    val serverOld = FoodMealRecord("srv-1", "2026-12-14", "pranzo", "chat", null, null,
        listOf(item("Pasta", 400.0)))
    // Server, fuso dopo sync: id server, externalRequestId = UUID client diverso.
    val serverMerged = FoodMealRecord("srv-2", "2026-12-20", "cena", "chat", null, "client-uuid-9",
        listOf(item("Pollo", 300.0)))
    // Locale da chat (build 940, caso E27): id deterministico = externalRequestId.
    val localChat = FoodMealRecord("loc-skyr", "2026-12-27", "postworkout", "chat", null, "loc-skyr",
        listOf(item("skyr lidl", 136.0)))
    // Locale da Diario: UUID client = externalRequestId, giorno senza snapshot.
    val localDiario = FoodMealRecord("loc-diario", "2026-12-26", "colazione", "app", null, "loc-diario",
        listOf(item("Fiocchi avena", 190.0)))

    check(!isLocalOnlyMeal(serverOld)) { "server ext nullo non e' solo-locale" }
    check(!isLocalOnlyMeal(serverMerged)) { "server fuso (ext != id) non e' solo-locale" }
    check(isLocalOnlyMeal(localChat) && isLocalOnlyMeal(localDiario)) { "creati in app = solo-locali" }
    check(localOnlyMeals(listOf(serverOld, localChat, serverMerged, localDiario)) ==
        listOf(localChat, localDiario)) { "selezione solo-locali esatta" }

    // Snapshot daily esistono solo il 14 e il 20: i diari da snapshot
    // contengono solo i due pasti server. Il 26 e il 27 non hanno snapshot.
    fun snap(date: String) = DaySnapshot.from(
        listOf(DailyValueRecord("steps", date, 1000.0, null, "google_health")), date)
    val snapshots = listOf(snap("2026-12-14"), snap("2026-12-20"))
    val snapshotDiaries = listOf(
        DayDiary("2026-12-14", listOf(serverOld)),
        DayDiary("2026-12-20", listOf(serverMerged)),
    )
    val allMeals = listOf(serverOld, serverMerged, localChat, localDiario)

    val complete = completeDiaries(snapshotDiaries, allMeals)
    check(complete.flatMap { it.meals }.map { it.backendId }.toSet() ==
        setOf("srv-1", "srv-2", "loc-skyr", "loc-diario")) {
        "completeDiaries deve includere i pasti senza snapshot: ${complete.flatMap { it.meals }.map { it.backendId }}"
    }
    check(completeDiaries(snapshotDiaries, listOf(serverOld, serverMerged)) == snapshotDiaries) {
        "nessun pasto mancante = diari invariati"
    }
    check(completeDiaries(emptyList(), allMeals).size == 4) { "da soli pasti: 4 giorni" }

    val export = buildExport(snapshots, complete, emptyList(), emptyList(), "2026-12-27T08:30:00Z")
    check(export.counts.meals == 4 && export.counts.items == 4) { "conteggi export: ${export.counts.summaryText}" }
    check(export.localOnlyMeals == 2) { "solo-locali dichiarati: ${export.localOnlyMeals}" }
    check(export.headerText.contains("solo su questo telefono")) { "header dichiara i solo-locali: ${export.headerText}" }
    check(export.exportJson.contains("loc-skyr") && export.exportJson.contains("loc-diario")) {
        "export completo contiene entrambi i pasti solo-locali"
    }
    val verified = verifyExport(export.exportJson)
    check(verified.ok && verified.counts == export.counts) { "export completo verificato: ${verified.message}" }

    // Roundtrip: il parse restituisce i pasti solo-locali con id ed ext intatti
    // (la reimportazione dopo reinstallazione li rifonde senza duplicati).
    val parsed = parseBackup(export.exportJson)
    check(parsed.ok && parsed.parsed != null) { "parse export: ${parsed.message}" }
    val roundtrip = parsed.parsed!!.meals.filter { it.backendId.startsWith("loc-") }
    check(roundtrip.size == 2 && roundtrip.all { isLocalOnlyMeal(it) }) {
        "roundtrip solo-locali: ${roundtrip.map { it.backendId }}"
    }

    // Export dedicato solo-locali: contiene solo loro, verificabile da solo.
    check(export.localOnlyExportJson.isNotEmpty()) { "export dedicato presente" }
    val onlyVerified = verifyExport(export.localOnlyExportJson)
    check(onlyVerified.ok && onlyVerified.counts?.meals == 2) { "export dedicato verificato: ${onlyVerified.message}" }
    val onlyParsed = parseBackup(export.localOnlyExportJson)
    check(onlyParsed.parsed!!.meals.map { it.backendId }.toSet() == setOf("loc-skyr", "loc-diario")) {
        "export dedicato contiene solo i solo-locali"
    }
    check(!export.localOnlyExportJson.contains("srv-1")) { "niente pasti server nel dedicato" }

    // Nessun solo-locale: nessun documento dedicato, header pulito.
    val clean = buildExport(snapshots, snapshotDiaries, emptyList(), emptyList(), "2026-12-27T08:30:00Z")
    check(clean.localOnlyMeals == 0 && clean.localOnlyExportJson.isEmpty() &&
        !clean.headerText.contains("solo su questo telefono")) { "senza solo-locali: header pulito" }

    // Determinismo anche con input in ordine diverso.
    val shuffled = buildExport(snapshots.reversed(), complete.reversed(), emptyList(), emptyList(), "2026-12-27T08:30:00Z")
    check(shuffled.exportJson == export.exportJson && shuffled.localOnlyExportJson == export.localOnlyExportJson) {
        "export deterministico indipendente dall'ordine"
    }

    println("ExportPastiLocali690Check OK: classificazione solo-locale sulle forme reali, completeDiaries include i pasti senza snapshot, export completo+deticato verificati (checksum) e roundtrip parse senza perdite")
}
