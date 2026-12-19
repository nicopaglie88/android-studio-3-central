import it.evoluzione.evo4.data.fitbit.FitbitApiPlan
import it.evoluzione.evo4.data.fitbit.FitbitMapping
import it.evoluzione.evo4.data.fitbit.FitbitPayloadParsing

/**
 * Verifica host parsing payload Fitbit (passo 31): forme ufficiali v1 dei
 * 5 endpoint assemblate in FitbitDaySummary e poi mappate da FitbitMapping
 * sui valori reali 2026-12-18 (passi 24110, sonno 370); distanza presa da
 * totalDistance (non trackerDistance), ultima pesata per orario, spo2/hrv
 * solo della data giusta, endpoint mancante dichiarato con campi null mai
 * zero, sonno classico senza fasi, malformato rifiutato, data non ISO rifiutata.
 */
fun main() {
    val date = "2026-12-18"
    val ep = FitbitApiPlan.endpointsFor(date)
    val activities = """{"summary":{"steps":24110,"floors":12,"restingHeartRate":58,"distances":[{"activity":"trackerDistance","distance":16.90},{"activity":"totalDistance","distance":17.25},{"activity":"veryActiveDistance","distance":3.10}]}}"""
    val sleep = """{"summary":{"totalMinutesAsleep":370,"stages":{"deep":60,"light":180,"rem":90,"wake":40}}}"""
    val weight = """{"weight":[{"weight":83.1,"date":"2026-12-18","time":"07:15:00"},{"weight":82.4,"date":"2026-12-18","time":"21:40:00"}]}"""
    val spo2 = """[{"dateTime":"2026-12-17","value":{"avg":95.0}},{"dateTime":"2026-12-18","value":{"avg":96.5,"min":91.0,"max":99.0}}]"""
    val hrv = """[{"dateTime":"2026-12-18","value":{"dailyRmssd":42.0,"deepRmssd":48.5}}]"""

    val full = FitbitPayloadParsing.assemble(date, mapOf(ep[0] to activities, ep[1] to sleep, ep[2] to weight, ep[3] to spo2, ep[4] to hrv))
    check(full.missingEndpoints.isEmpty()) { "nessun endpoint mancante: ${full.missingEndpoints}" }
    val s = full.summary
    check(s.steps == 24110L && s.floors == 12L && s.restingHrBpm == 58L) { "activities: $s" }
    check(s.distanceKm == 17.25) { "distanza totalDistance non tracker: ${s.distanceKm}" }
    check(s.sleepTotalMin == 370L && s.sleepDeepMin == 60L && s.sleepWakeMin == 40L) { "sleep: $s" }
    check(s.weightKg == 82.4) { "ultima pesata per orario: ${s.weightKg}" }
    check(s.spo2AvgPercent == 96.5) { "spo2 del giorno giusto: ${s.spo2AvgPercent}" }
    check(s.hrvDailyRmssdMs == 42.0) { "hrv: ${s.hrvDailyRmssdMs}" }

    // End-to-end: assemblato -> mappatura backend, 12 record source fitbit.
    val mapped = FitbitMapping.mapDay(s)
    check(mapped.records.size == 12 && mapped.rejected.isEmpty() && mapped.records.all { it.source == "fitbit" }) { "mappatura end-to-end: $mapped" }

    // Endpoint mancanti: dichiarati in ordine di piano, campi null mai zero.
    val partial = FitbitPayloadParsing.assemble(date, mapOf(ep[0] to activities))
    check(partial.missingEndpoints == ep.drop(1)) { "mancanti dichiarati: ${partial.missingEndpoints}" }
    check(partial.summary.steps == 24110L && partial.summary.sleepTotalMin == null && partial.summary.weightKg == null) { "parziale onesto: ${partial.summary}" }
    check(FitbitMapping.mapDay(partial.summary).records.size == 4) { "parziale mappa solo activities" }

    // Sonno classico senza stages: totale presente, fasi null non inventate.
    val classic = FitbitPayloadParsing.sleep("""{"summary":{"totalMinutesAsleep":300}}""")
    check(classic.sleepTotalMin == 300L && classic.sleepDeepMin == null && classic.sleepRemMin == null) { "classico: $classic" }

    // Spo2/hrv di un altro giorno: nessun valore attribuito a questo giorno.
    val wrongDay = FitbitPayloadParsing.assemble(date, mapOf(ep[3] to spo2.replace("2026-12-18", "2026-12-16"), ep[4] to """[]"""))
    check(wrongDay.summary.spo2AvgPercent == null && wrongDay.summary.hrvDailyRmssdMs == null) { "altro giorno ignorato: ${wrongDay.summary}" }

    // Malformato e data non ISO: rifiutati, mai dati parziali inventati.
    check(runCatching { FitbitPayloadParsing.activities("""{"summary":""") }.isFailure) { "malformato rifiutato" }
    check(runCatching { FitbitPayloadParsing.assemble("18/12/2026", emptyMap()) }.isFailure) { "data non ISO rifiutata" }

    println("FitbitPayloadCheck OK: 5 payload ufficiali assemblati (totalDistance 17,25, ultima pesata 82,4, spo2/hrv solo data giusta), end-to-end 12 record fitbit, endpoint mancanti dichiarati con null mai zero, sonno classico senza fasi inventate, malformato e data non ISO rifiutati")
}
