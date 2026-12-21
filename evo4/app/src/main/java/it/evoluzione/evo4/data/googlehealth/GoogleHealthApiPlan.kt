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
 * - base https://health.googleapis.com/v4, endpoint list:
 *   GET /users/me/dataTypes/{dataType}/dataPoints (con paginazione
 *   nextPageToken): EVO archivia i punti GREZZI e ricalcola le proprie
 *   elaborazioni, mai i totali aggregati di Google;
 * - ECCEZIONE dichiarata (passo 242/243, prova sul campo sonda 3 vie +
 *   documentazione ufficiale): i tipi in [ROLLUP_ONLY_TYPES] NON
 *   supportano list («List is not supported… supported: rollup,
 *   dailyRollUp») e si scaricano SOLO via POST
 *   /users/me/dataTypes/{dataType}/dataPoints:dailyRollUp (finestre
 *   civili di 1 giorno): per loro Google non espone punti grezzi, quindi
 *   l'elaborazione EVO parte dai DailyRollupDataPoint archiviati tali e
 *   quali, dichiarati rollup e mai spacciati per grezzi;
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
     * Tipi ROLLUP-ONLY del piano (passo 243): list NON supportato da
     * Google, solo dailyRollUp. `total-calories` e' anch'esso
     * rollup-only lato Google ma resta FUORI dal piano app: non
     * mappato (vedi GoogleHealthMapping), solo archiviato dal fetcher.
     */
    val ROLLUP_ONLY_TYPES: List<String> = listOf("floors")

    /**
     * URL list per un tipo dato. Tipo rollup-only o sconosciuto = null,
     * mai URL inventate (list su floors fallirebbe lato Google).
     * [pageToken] vuoto = prima pagina; il fetcher segue nextPageToken
     * fino a esaurimento e passa TUTTE le pagine al parsing.
     */
    fun listUrl(dataType: String, pageToken: String? = null, pageSize: Int = 1000): String? {
        if (dataType !in DATA_TYPES) return null
        if (dataType in ROLLUP_ONLY_TYPES) return null
        if (pageSize !in 1..1000) return null
        val base = "$BASE_URL/users/me/dataTypes/$dataType/dataPoints?pageSize=$pageSize"
        return if (pageToken.isNullOrEmpty()) base else "$base&pageToken=$pageToken"
    }

    /**
     * URL dailyRollUp per un tipo ROLLUP-ONLY (passo 243): POST con
     * corpo {range civile [start,end), windowSizeDays=1, pageSize,
     * pageToken} costruito dal fetcher, mai da qui. Tipo non
     * rollup-only = null: per gli altri tipi dailyRollUp non si usa,
     * EVO ricalcola dai grezzi list.
     */
    fun dailyRollUpUrl(dataType: String): String? {
        if (dataType !in ROLLUP_ONLY_TYPES) return null
        return "$BASE_URL/users/me/dataTypes/$dataType/dataPoints:dailyRollUp"
    }

    /** I tipi del piano hanno senso solo dentro una finestra di date ISO valide. */
    fun isValidWindow(startIso: String, endIso: String): Boolean =
        FitbitMapping.isIsoDate(startIso) && FitbitMapping.isIsoDate(endIso) && startIso <= endIso
}
