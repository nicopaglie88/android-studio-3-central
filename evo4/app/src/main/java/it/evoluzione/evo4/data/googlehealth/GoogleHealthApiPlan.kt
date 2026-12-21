package it.evoluzione.evo4.data.googlehealth

import it.evoluzione.evo4.data.fitbit.FitbitMapping

/**
 * Piano chiamate Google Health API v4 (passo 236, lato dati puro: nessuna
 * rete, nessun token, nessun OAuth qui).
 *
 * Base del canale server approvato da Nicola il 2026-12-21 (ARCHITETTURA
 * DATI in GOAL.md): la vecchia Fitbit Web API e' stata spenta da Google
 * il 2026-11-02 (HTTP 410) e i passi 30-32 (payload Fitbit legacy) NON
 * sono la base del fetcher. Forme verificate il 2026-12-21 sulla
 * documentazione ufficiale Google (developers.google.com/health,
 * «API specifications» e riferimento REST v4 users.dataTypes.dataPoints):
 * - base https://health.googleapis.com/v4, UN solo modello di endpoint:
 *   GET /users/me/dataTypes/{dataType}/dataPoints (metodo list, con
 *   paginazione nextPageToken; esistono anche reconcile/rollUp/
 *   dailyRollUp, non usati qui: EVO archivia i punti GREZZI e ricalcola
 *   le proprie elaborazioni, mai i totali aggregati di Google);
 * - scope OAuth 2.0 Google «googlehealth.*», tutti Restricted: in
 *   modalita' test il consenso scade in fretta e va rinnovato, la
 *   produzione richiede la verifica privacy/sicurezza di Google;
 * - i punti portano l'intervallo in tempo civile (civilStartTime/
 *   civilEndTime con date {year, month, day}) o il campione con
 *   civilTime: l'attribuzione al giorno usa il tempo civile dell'utente,
 *   mai UTC grezzo.
 *
 * Il fetcher server (Supabase Edge Function, lotto successivo) usera'
 * questo piano: progetto Google Cloud + consenso OAuth di Nicola da
 * chiedere UNA volta quando il lotto e' pronto (intervento specifico,
 * non aggirabile da qui). I payload grezzi scaricati vanno archiviati
 * tali e quali su Supabase PRIMA del parsing: [GoogleHealthPayloadParsing]
 * e' l'elaborazione EVO, separata e ricalcolabile dai grezzi.
 */
object GoogleHealthApiPlan {
    const val BASE_URL: String = "https://health.googleapis.com/v4"

    /** Tipi dato letti da EVO, nell'ordine di assemblaggio del giorno. */
    val DATA_TYPES: List<String> = listOf(
        "steps",
        "distance",
        "floors",
        "sleep",
        "daily-resting-heart-rate",
        "weight",
        "daily-oxygen-saturation",
        "daily-heart-rate-variability",
    )

    /**
     * Scope sola lettura minimi per i tipi sopra (mappatura ufficiale
     * dagli scope Fitbit legacy): activity/floors/distance ->
     * activity_and_fitness; sleep -> sleep; FC a riposo, peso, SpO2,
     * HRV -> health_metrics_and_measurements.
     */
    val SCOPES: List<String> = listOf(
        "https://www.googleapis.com/auth/googlehealth.activity_and_fitness.readonly",
        "https://www.googleapis.com/auth/googlehealth.sleep.readonly",
        "https://www.googleapis.com/auth/googlehealth.health_metrics_and_measurements.readonly",
    )

    /**
     * URL list per un tipo dato. Data non ISO = null, mai URL inventate.
     * [pageToken] vuoto = prima pagina; il fetcher segue nextPageToken
     * fino a esaurimento e passa TUTTE le pagine al parsing.
     */
    fun listUrl(dataType: String, pageToken: String? = null, pageSize: Int = 1000): String? {
        if (dataType !in DATA_TYPES) return null
        if (pageSize !in 1..1000) return null
        val base = "$BASE_URL/users/me/dataTypes/$dataType/dataPoints?pageSize=$pageSize"
        return if (pageToken.isNullOrEmpty()) base else "$base&pageToken=$pageToken"
    }

    /** I tipi del piano hanno senso solo dentro una finestra di date ISO valide. */
    fun isValidWindow(startIso: String, endIso: String): Boolean =
        FitbitMapping.isIsoDate(startIso) && FitbitMapping.isIsoDate(endIso) && startIso <= endIso
}
