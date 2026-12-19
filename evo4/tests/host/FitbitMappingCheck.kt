import it.evoluzione.evo4.data.fitbit.FitbitApiPlan
import it.evoluzione.evo4.data.fitbit.FitbitDaySummary
import it.evoluzione.evo4.data.fitbit.FitbitMapping
import it.evoluzione.evo4.data.model.DailyValueRecord
import it.evoluzione.evo4.data.sync.SyncEngine

/**
 * Verifica host mappatura Fitbit (passo 30): codici/unita' reali del backend
 * (stessi della mappatura HC, passo 26), source fitbit distinta, giorno con
 * i valori reali 2026-12-18 (passi 24110, sonno 370), null = nessun record
 * mai zero, fuori range scartati e dichiarati, replay idempotente via
 * SyncEngine, piano chiamate Web API con data non ISO rifiutata.
 */
fun main() {
    val real = FitbitMapping.mapDay(
        FitbitDaySummary(
            recordDate = "2026-12-18",
            steps = 24_110L,
            distanceKm = 17.25,
            floors = 12L,
            restingHrBpm = 58L,
            sleepTotalMin = 370L,
            sleepDeepMin = 60L,
            sleepLightMin = 180L,
            sleepRemMin = 90L,
            sleepWakeMin = 40L,
            weightKg = 82.4,
            spo2AvgPercent = 96.5,
            hrvDailyRmssdMs = 42.0,
        )
    )
    check(real.rejected.isEmpty()) { "giorno completo senza rifiuti: ${real.rejected}" }
    check(real.records.size == 12) { "12 codici mappati: ${real.records.size}" }
    val byCode = real.records.associateBy { it.parameterCode }
    check(byCode["steps"]?.valueNumeric == 24_110.0 && byCode["steps"]?.unit == "passi") { "passi: ${byCode["steps"]}" }
    check(byCode["distance_km"]?.valueNumeric == 17.25 && byCode["distance_km"]?.unit == "km") { "distanza gia' km, nessuna conversione: ${byCode["distance_km"]}" }
    check(byCode["sleep_duration_min"]?.valueNumeric == 370.0) { "sonno totale: ${byCode["sleep_duration_min"]}" }
    check(byCode["sleep_awake_min"]?.valueNumeric == 40.0) { "wake Fitbit -> veglia: ${byCode["sleep_awake_min"]}" }
    check(byCode["weight_kg"]?.valueNumeric == 82.4) { "peso: ${byCode["weight_kg"]}" }
    check(real.records.all { it.source == "fitbit" }) { "source fitbit distinta da health_connect" }

    // Assenti = nessun record, mai zero inventato.
    val empty = FitbitMapping.mapDay(FitbitDaySummary(recordDate = "2026-12-18"))
    check(empty.records.isEmpty() && empty.rejected.isEmpty()) { "giorno vuoto onesto: $empty" }

    // Fuori range: scartati e dichiarati, il campo valido resta.
    val bad = FitbitMapping.mapDay(
        FitbitDaySummary(recordDate = "2026-12-18", steps = 250_000L, spo2AvgPercent = 140.0, weightKg = 500.0, restingHrBpm = 72L)
    )
    check(bad.records.map { it.parameterCode } == listOf("resting_hr_bpm")) { "solo FC valida: ${bad.records}" }
    check(bad.rejected.size == 3) { "3 rifiuti dichiarati: ${bad.rejected}" }

    // Data non ISO: nessun record e nessun endpoint.
    val badDate = FitbitMapping.mapDay(FitbitDaySummary(recordDate = "18/12/2026", steps = 100L))
    check(badDate.records.isEmpty() && badDate.rejected.single().contains("recordDate")) { "data non ISO rifiutata: $badDate" }
    check(FitbitApiPlan.endpointsFor("18/12/2026").isEmpty()) { "nessun endpoint per data non ISO" }

    // Piano chiamate: 5 percorsi giornalieri, scope sola lettura dichiarati.
    val endpoints = FitbitApiPlan.endpointsFor("2026-12-18")
    check(endpoints.size == 5 && endpoints.all { it.contains("2026-12-18") }) { "5 endpoint datati: $endpoints" }
    check(endpoints.any { it.startsWith("/1/user/-/sleep/") } && endpoints.any { it.startsWith("/1/user/-/hrv/") }) { "sleep e hrv inclusi" }
    check(FitbitApiPlan.SCOPES == listOf("activity", "sleep", "heartrate", "weight", "oxygen_saturation", "heart_rate_variability")) { "scope: ${FitbitApiPlan.SCOPES}" }

    // Replay idempotente sullo stesso giorno: 0 duplicati; correzione = 1 update.
    val store = mutableMapOf<String, DailyValueRecord>()
    val first = SyncEngine.applyDailyValues(store, real.records)
    val replay = SyncEngine.applyDailyValues(store, real.records)
    check(first.inserted == 12 && replay.inserted == 0 && replay.skipped == 12 && store.size == 12) {
        "replay senza duplicati: first=$first replay=$replay"
    }
    val corrected = SyncEngine.applyDailyValues(store, FitbitMapping.mapDay(FitbitDaySummary(recordDate = "2026-12-18", steps = 24_500L)).records)
    check(corrected.updated == 1 && store.size == 12) { "correzione senza duplicati: $corrected" }

    // Piu' giorni: ordine crescente, rifiuti datati.
    val multi = FitbitMapping.mapDays(
        listOf(
            FitbitDaySummary(recordDate = "2026-12-18", steps = 100L),
            FitbitDaySummary(recordDate = "2026-12-17", steps = 200L, weightKg = 1.0),
        )
    )
    check(multi.records.map { it.recordDate } == listOf("2026-12-17", "2026-12-18")) { "ordine crescente: ${multi.records}" }
    check(multi.rejected.single().startsWith("2026-12-17 weight_kg")) { "rifiuto datato: ${multi.rejected}" }

    println("FitbitMappingCheck OK: 12 codici backend reali source fitbit, distanza gia' km senza conversioni, wake->veglia, null mai zero, 3 fuori range dichiarati, data non ISO rifiutata, piano 5 endpoint + 6 scope, replay 0 duplicati e correzione 1 update")
}
