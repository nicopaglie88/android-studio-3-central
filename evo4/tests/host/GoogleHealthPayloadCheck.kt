import it.evoluzione.evo4.data.googlehealth.GoogleHealthApiPlan
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMapping
import it.evoluzione.evo4.data.googlehealth.GoogleHealthPayloadParsing

/**
 * Verifica host parsing payload Google Health API v4 (passo 236): forme
 * ufficiali REST v4 (riferimento developers.google.com/health verificato
 * il 2026-12-21) assemblate in GoogleHealthDaySummary e poi mappate da
 * GoogleHealthMapping sui valori reali 2026-12-18 (passi 24110, sonno
 * 370, peso 82,4, FC riposo 58, SpO2 96,5, HRV 42,0, distanza 17,25 km,
 * piani 12): int64 come stringhe JSON, attribuzione al giorno in tempo
 * CIVILE (mai UTC grezzo), somma intraday EVO dei punti grezzi, sonno
 * mainSleep con pisolino escluso e giorno = fine sessione, ultima
 * pesata del giorno, tipi giornalieri solo della data giusta,
 * paginazione, tipi mancanti dichiarati con campi null mai zero,
 * sonno senza summary calcolato dai segmenti, malformato e data non
 * ISO rifiutati.
 */
fun main() {
    val date = "2026-12-18"
    // Steps in 2 pagine: 20000 civili + 4000 civili + 110 da ripiego
    // istante+offset (23:30Z del 17 + 3600s = 00:30 locale del 18);
    // un punto civile del 17 (9999) NON deve entrare nel totale.
    val stepsPage1 = """{"dataPoints":[
      {"steps":{"interval":{"startTime":"2026-12-18T07:00:00Z","startUtcOffset":"3600s","endTime":"2026-12-18T12:00:00Z","endUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":8,"minutes":0}},"civilEndTime":{"date":{"year":2026,"month":12,"day":18}}},"count":"20000"}},
      {"steps":{"interval":{"startTime":"2026-12-17T10:00:00Z","startUtcOffset":"3600s","endTime":"2026-12-17T11:00:00Z","endUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":17}}},"count":"9999"}}
    ],"nextPageToken":"p2"}"""
    val stepsPage2 = """{"dataPoints":[
      {"steps":{"interval":{"startTime":"2026-12-18T13:00:00Z","startUtcOffset":"3600s","endTime":"2026-12-18T18:00:00Z","endUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18}}},"count":"4000"}},
      {"steps":{"interval":{"startTime":"2026-12-17T23:30:00Z","startUtcOffset":"3600s","endTime":"2026-12-17T23:45:00Z","endUtcOffset":"3600s"},"count":"110"}}
    ]}"""
    val distance = """{"dataPoints":[
      {"distance":{"interval":{"startTime":"2026-12-18T07:00:00Z","startUtcOffset":"3600s","endTime":"2026-12-18T20:00:00Z","endUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18}}},"millimeters":"17250000"}},
      {"distance":{"interval":{"startTime":"2026-12-17T07:00:00Z","startUtcOffset":"3600s","endTime":"2026-12-17T20:00:00Z","endUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":17}}},"millimeters":"5000000"}}
    ]}"""
    // Floors ROLLUP-ONLY (passo 243): pagina dailyRollUp, non list.
    val floors = """{"rollupDataPoints":[
      {"civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":0,"minutes":0}},"civilEndTime":{"date":{"year":2026,"month":12,"day":19},"time":{"hours":0,"minutes":0}},"floors":{"countSum":"12"}}
    ]}"""
    // Sonno principale (mainSleep, fine civile 18) + pisolino stesso
    // giorno (escluso) + sessione che finisce il 17 (esclusa).
    val sleep = """{"dataPoints":[
      {"sleep":{"interval":{"startTime":"2026-12-17T21:40:00Z","startUtcOffset":"3600s","endTime":"2026-12-18T04:50:00Z","endUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":17}},"civilEndTime":{"date":{"year":2026,"month":12,"day":18}}},"type":"STAGES","metadata":{"mainSleep":true,"nap":false},"summary":{"minutesAsleep":"370","minutesAwake":"40","stagesSummary":[{"type":"DEEP","minutes":"60","count":"4"},{"type":"LIGHT","minutes":"180","count":"12"},{"type":"REM","minutes":"90","count":"6"},{"type":"AWAKE","minutes":"40","count":"5"}]}}},
      {"sleep":{"interval":{"startTime":"2026-12-18T13:00:00Z","startUtcOffset":"3600s","endTime":"2026-12-18T13:45:00Z","endUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18}},"civilEndTime":{"date":{"year":2026,"month":12,"day":18}}},"type":"STAGES","metadata":{"mainSleep":false,"nap":true},"summary":{"minutesAsleep":"45","minutesAwake":"0","stagesSummary":[{"type":"LIGHT","minutes":"45","count":"1"}]}}},
      {"sleep":{"interval":{"startTime":"2026-12-16T22:00:00Z","startUtcOffset":"3600s","endTime":"2026-12-17T05:00:00Z","endUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":16}},"civilEndTime":{"date":{"year":2026,"month":12,"day":17}}},"type":"STAGES","metadata":{"mainSleep":true},"summary":{"minutesAsleep":"400","minutesAwake":"20","stagesSummary":[]}}}
    ]}"""
    val resting = """{"dataPoints":[
      {"dailyRestingHeartRate":{"date":{"year":2026,"month":12,"day":17},"beatsPerMinute":"70"}},
      {"dailyRestingHeartRate":{"date":{"year":2026,"month":12,"day":18},"beatsPerMinute":"58"}}
    ]}"""
    val weight = """{"dataPoints":[
      {"weight":{"sampleTime":{"physicalTime":"2026-12-18T06:15:00Z","utcOffset":"3600s","civilTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":7,"minutes":15}}},"weightGrams":83100}},
      {"weight":{"sampleTime":{"physicalTime":"2026-12-18T20:40:00Z","utcOffset":"3600s","civilTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":21,"minutes":40}}},"weightGrams":82400}},
      {"weight":{"sampleTime":{"physicalTime":"2026-12-17T20:40:00Z","utcOffset":"3600s","civilTime":{"date":{"year":2026,"month":12,"day":17}}},"weightGrams":84000}}
    ]}"""
    val spo2 = """{"dataPoints":[
      {"dailyOxygenSaturation":{"date":{"year":2026,"month":12,"day":18},"averagePercentage":96.5,"lowerBoundPercentage":94.0,"upperBoundPercentage":99.0}}
    ]}"""
    val hrv = """{"dataPoints":[
      {"dailyHeartRateVariability":{"date":{"year":2026,"month":12,"day":18},"averageHeartRateVariabilityMilliseconds":42.0}}
    ]}"""

    val full = GoogleHealthPayloadParsing.assemble(date, mapOf(
        "steps" to listOf(stepsPage1, stepsPage2),
        "distance" to listOf(distance),
        "floors" to listOf(floors),
        "sleep" to listOf(sleep),
        "daily-resting-heart-rate" to listOf(resting),
        "weight" to listOf(weight),
        "daily-oxygen-saturation" to listOf(spo2),
        "daily-heart-rate-variability" to listOf(hrv),
    ))
    check(full.missingDataTypes.isEmpty()) { "nessun tipo mancante: ${full.missingDataTypes}" }
    val s = full.summary
    check(s.steps == 24110L) { "steps somma civile 20000+4000+110 (17 escluso, ripiego offset): ${s.steps}" }
    check(s.distanceKm == 17.25) { "distanza mm->km solo giorno giusto: ${s.distanceKm}" }
    check(s.floors == 12L) { "floors: ${s.floors}" }
    check(s.sleepTotalMin == 370L && s.sleepDeepMin == 60L && s.sleepLightMin == 180L && s.sleepRemMin == 90L && s.sleepWakeMin == 40L) { "sleep mainSleep, nap escluso: $s" }
    check(s.restingHrBpm == 58L) { "resting solo data giusta: ${s.restingHrBpm}" }
    check(s.weightKg == 82.4) { "ultima pesata grammi->kg: ${s.weightKg}" }
    check(s.spo2AvgPercent == 96.5) { "spo2: ${s.spo2AvgPercent}" }
    check(s.hrvDailyRmssdMs == 42.0) { "hrv: ${s.hrvDailyRmssdMs}" }

    // End-to-end: assemblato -> mappatura backend, 12 record source google_health.
    val mapped = GoogleHealthMapping.mapDay(s)
    check(mapped.records.size == 12 && mapped.rejected.isEmpty() && mapped.records.all { it.source == "google_health" }) { "mappatura end-to-end: $mapped" }

    // Tipi mancanti: dichiarati in ordine di piano, campi null mai zero.
    val partial = GoogleHealthPayloadParsing.assemble(date, mapOf("steps" to listOf(stepsPage1, stepsPage2)))
    check(partial.missingDataTypes == GoogleHealthApiPlan.DATA_TYPES.drop(1)) { "mancanti dichiarati: ${partial.missingDataTypes}" }
    check(partial.summary.steps == 24110L && partial.summary.sleepTotalMin == null && partial.summary.weightKg == null) { "parziale onesto: ${partial.summary}" }
    check(GoogleHealthMapping.mapDay(partial.summary).records.size == 1) { "parziale mappa solo steps" }

    // Sonno senza summary: fasi e totale calcolati dai segmenti reali.
    val noSummary = """{"dataPoints":[
      {"sleep":{"interval":{"startTime":"2026-12-17T22:00:00Z","startUtcOffset":"3600s","endTime":"2026-12-18T02:30:00Z","endUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":17}},"civilEndTime":{"date":{"year":2026,"month":12,"day":18}}},"type":"STAGES","metadata":{"mainSleep":true},"stages":[
        {"startTime":"2026-12-17T22:00:00Z","startUtcOffset":"3600s","endTime":"2026-12-17T23:00:00Z","endUtcOffset":"3600s","type":"DEEP"},
        {"startTime":"2026-12-17T23:00:00Z","startUtcOffset":"3600s","endTime":"2026-12-18T01:00:00Z","endUtcOffset":"3600s","type":"LIGHT"},
        {"startTime":"2026-12-18T01:00:00Z","startUtcOffset":"3600s","endTime":"2026-12-18T01:30:00Z","endUtcOffset":"3600s","type":"AWAKE"}
      ]}}
    ]}"""
    val seg = GoogleHealthPayloadParsing.assemble(date, mapOf("sleep" to listOf(noSummary))).summary
    check(seg.sleepTotalMin == 180L && seg.sleepDeepMin == 60L && seg.sleepLightMin == 120L && seg.sleepWakeMin == 30L && seg.sleepRemMin == null) { "segmenti senza summary: $seg" }

    // Malformato e data non ISO: rifiutati, mai dati parziali inventati.
    check(runCatching { GoogleHealthPayloadParsing.assemble(date, mapOf("steps" to listOf("""{"dataPoints":"""))) }.isFailure) { "malformato rifiutato" }
    check(runCatching { GoogleHealthPayloadParsing.assemble("18/12/2026", emptyMap()) }.isFailure) { "data non ISO rifiutata" }

    println("GoogleHealthPayloadCheck OK: payload v4 ufficiali assemblati (steps civili 24110 con ripiego offset, mm->km 17,25, mainSleep 370 con nap escluso, ultima pesata 82,4 da grammi, giornalieri solo data giusta), end-to-end 12 record google_health, paginazione, tipi mancanti dichiarati con null mai zero, sonno senza summary dai segmenti, malformato e data non ISO rifiutati")
}
