import it.evoluzione.evo4.data.health.HealthConnectMapping
import it.evoluzione.evo4.data.health.HealthConnectPlan
import it.evoluzione.evo4.data.health.HcDayAggregate
import it.evoluzione.evo4.data.health.TotalCaloriesSourceLogic
import it.evoluzione.evo4.data.model.DailyValueRecord
import java.io.File

/**
 * Lotto 602: kcal totali del giorno da Health Connect (sistema EVO 2.0).
 * (1) mapping: TotalCaloriesBurnedRecord aggregato -> total_calories_kcal
 * source health_connect; assente = nessun record; fuori range = rifiuto
 * dichiarato. (2) permesso READ_TOTAL_CALORIES_BURNED nel piano e nel
 * manifest reale. (3) lettore: metrica ENERGY_TOTAL dell'AAR 1.1.0.
 * (4) preferenza: il totale server non sovrascrive il totale HC locale;
 * archivio server = riserva; altri codici intoccati.
 */
fun main() {
    // (1) Mapping.
    val day = HealthConnectMapping.mapDay(
        HcDayAggregate(recordDate = "2026-11-23", totalCaloriesKcal = 4330.0)
    )
    val rec = day.records.singleOrNull { it.parameterCode == "total_calories_kcal" }
    check(rec != null && rec.valueNumeric == 4330.0 && rec.source == "health_connect" && rec.unit == "kcal") {
        "mapping totale HC: $day"
    }
    check(day.rejected.isEmpty()) { "4330 kcal dentro il range: ${day.rejected}" }
    val absent = HealthConnectMapping.mapDay(HcDayAggregate(recordDate = "2026-11-23"))
    check(absent.records.none { it.parameterCode == "total_calories_kcal" }) { "assente = nessun record inventato" }
    val out = HealthConnectMapping.mapDay(
        HcDayAggregate(recordDate = "2026-11-23", totalCaloriesKcal = 99_999.0)
    )
    check(out.records.none { it.parameterCode == "total_calories_kcal" } &&
        out.rejected.any { it.startsWith("total_calories_kcal") }) { "fuori range rifiutato e dichiarato: $out" }

    // (2) Permesso nel piano e nel manifest.
    check("android.permission.health.READ_TOTAL_CALORIES_BURNED" in HealthConnectPlan.READ_PERMISSIONS) {
        "permesso totale nel piano"
    }
    check(HealthConnectPlan.READ_PERMISSIONS.size == 12) { "12 permessi: ${HealthConnectPlan.READ_PERMISSIONS.size}" }
    val manifest = File("app/src/main/AndroidManifest.xml").readText()
    check(manifest.contains("android.permission.health.READ_TOTAL_CALORIES_BURNED")) { "permesso nel manifest reale" }

    // (3) Lettore: aggregato ENERGY_TOTAL (nome verificato sull'AAR connect-client 1.1.0).
    val reader = File("app/src/main/java/it/evoluzione/evo4/data/health/HealthConnectReader.kt").readText()
    check(reader.contains("TotalCaloriesBurnedRecord.ENERGY_TOTAL")) { "lettore senza metrica totale" }
    check(reader.contains("totalCaloriesKcal = agg[TotalCaloriesBurnedRecord.ENERGY_TOTAL]")) { "lettore non passa il totale" }

    // Repository: il percorso server passa dal filtro di preferenza.
    val repo = File("app/src/main/java/it/evoluzione/evo4/data/repository/EvoRepository.kt").readText()
    check(repo.contains("TotalCaloriesSourceLogic") && repo.contains("filterServerIncoming")) {
        "syncDaily senza filtro di preferenza"
    }

    // (4) Preferenza di fonte.
    val hc = DailyValueRecord("total_calories_kcal", "2026-12-25", 2900.0, "kcal", "health_connect")
    val server = DailyValueRecord("total_calories_kcal", "2026-12-25", 3100.0, "kcal", "google_health")
    val steps = DailyValueRecord("steps", "2026-12-25", 9000.0, "passi", "google_health")
    val filtered = TotalCaloriesSourceLogic.filterServerIncoming(listOf(hc), listOf(server, steps))
    check(filtered == listOf(steps)) { "server non deve sovrascrivere HC, altri codici intatti: $filtered" }
    val reserve = TotalCaloriesSourceLogic.filterServerIncoming(emptyList(), listOf(server))
    check(reserve == listOf(server)) { "senza HC il server resta riserva: $reserve" }
    val otherDay = DailyValueRecord("total_calories_kcal", "2026-12-24", 2800.0, "kcal", "google_health")
    val kept = TotalCaloriesSourceLogic.filterServerIncoming(listOf(hc), listOf(otherDay))
    check(kept == listOf(otherDay)) { "giorno diverso non filtrato: $kept" }
    val nullHc = DailyValueRecord("total_calories_kcal", "2026-12-25", null, "kcal", "health_connect")
    val kept2 = TotalCaloriesSourceLogic.filterServerIncoming(listOf(nullHc), listOf(server))
    check(kept2 == listOf(server)) { "record HC senza valore non blocca la riserva: $kept2" }

    println("TotalCalories602Check OK")
}
