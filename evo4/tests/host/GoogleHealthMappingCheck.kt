import it.evoluzione.evo4.data.googlehealth.GoogleHealthApiPlan
import it.evoluzione.evo4.data.googlehealth.GoogleHealthDaySummary
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMapping

/**
 * Verifica host mappatura Google Health (passo 236): codici backend
 * reali con source «google_health» distinta, null mai zero, fuori range
 * scartati e dichiarati con gli stessi range degli altri canali, data
 * non ISO rifiutata, ordine crescente su piu' giorni, piano API
 * (base v4, tipi, scope Restricted sola lettura, URL list validati).
 */
fun main() {
    val day = GoogleHealthDaySummary(
        recordDate = "2026-12-18", steps = 24110, distanceKm = 17.25, floors = 12,
        restingHrBpm = 58, sleepTotalMin = 370, sleepDeepMin = 60, sleepLightMin = 180,
        sleepRemMin = 90, sleepWakeMin = 40, weightKg = 82.4, spo2AvgPercent = 96.5,
        hrvDailyRmssdMs = 42.0,
    )
    val mapped = GoogleHealthMapping.mapDay(day)
    check(mapped.records.size == 12 && mapped.rejected.isEmpty()) { "12 record: $mapped" }
    check(mapped.records.all { it.source == "google_health" && it.recordDate == "2026-12-18" }) { "source distinta: $mapped" }
    check(mapped.records.first { it.parameterCode == "distance_km" }.valueNumeric == 17.25) { "distanza km" }
    check(mapped.records.first { it.parameterCode == "hrv_ms" }.unit == "ms") { "unita' hrv" }

    // Giorno vuoto: nessun record, nessun rifiuto, nessuno zero inventato.
    val empty = GoogleHealthMapping.mapDay(GoogleHealthDaySummary(recordDate = "2026-12-18"))
    check(empty.records.isEmpty() && empty.rejected.isEmpty()) { "vuoto onesto: $empty" }

    // Fuori range: scartati e dichiarati, gli altri campi restano.
    val bad = GoogleHealthMapping.mapDay(day.copy(steps = 200_000, spo2AvgPercent = 30.0, weightKg = 500.0))
    check(bad.records.size == 9 && bad.rejected.size == 3) { "fuori range: $bad" }
    check(bad.rejected.any { it.startsWith("steps") } && bad.rejected.any { it.startsWith("spo2_percent") } && bad.rejected.any { it.startsWith("weight_kg") }) { "motivi dichiarati: ${bad.rejected}" }

    // Data non ISO: nessun record, rifiuto dichiarato.
    val badDate = GoogleHealthMapping.mapDay(day.copy(recordDate = "18/12/2026"))
    check(badDate.records.isEmpty() && badDate.rejected.size == 1) { "data non ISO: $badDate" }

    // Piu' giorni: ordine crescente, rifiuti per-giorno.
    val multi = GoogleHealthMapping.mapDays(listOf(
        day.copy(recordDate = "2026-12-19", steps = 100),
        day.copy(recordDate = "2026-12-17", steps = 200),
    ))
    check(multi.records.filter { it.parameterCode == "steps" }.map { it.recordDate } == listOf("2026-12-17", "2026-12-19")) { "ordine crescente: $multi" }

    // Piano API: base v4 ufficiale, 8 tipi, scope sola lettura, URL validati.
    check(GoogleHealthApiPlan.BASE_URL == "https://health.googleapis.com/v4") { "base v4" }
    check(GoogleHealthApiPlan.DATA_TYPES.size == 8 && GoogleHealthApiPlan.DATA_TYPES.first() == "steps") { "tipi piano" }
    check(GoogleHealthApiPlan.SCOPES.size == 3 && GoogleHealthApiPlan.SCOPES.all { it.endsWith(".readonly") }) { "scope readonly: ${GoogleHealthApiPlan.SCOPES}" }
    check(GoogleHealthApiPlan.listUrl("steps") == "https://health.googleapis.com/v4/users/me/dataTypes/steps/dataPoints?pageSize=1000") { "url steps" }
    check(GoogleHealthApiPlan.listUrl("sleep", "tok")!!.endsWith("&pageToken=tok")) { "url paginazione" }
    check(GoogleHealthApiPlan.listUrl("tipo-inventato") == null && GoogleHealthApiPlan.listUrl("steps", pageSize = 0) == null) { "url rifiutate" }
    check(GoogleHealthApiPlan.isValidWindow("2026-12-12", "2026-12-18") && !GoogleHealthApiPlan.isValidWindow("2026-12-18", "2026-12-12")) { "finestra valida" }

    println("GoogleHealthMappingCheck OK: 12 record source google_health sui codici reali, vuoto onesto senza zeri, fuori range dichiarati (steps/spo2/peso), data non ISO rifiutata, ordine crescente, piano v4 con scope readonly e URL list validati")
}
