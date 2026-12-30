package it.evoluzione.evo4.data.sync

import it.evoluzione.evo4.data.remote.HttpUrlConnectionNeonPoster
import it.evoluzione.evo4.data.remote.NeonHttpPoster
import it.evoluzione.evo4.data.remote.NeonRestConfig

/**
 * Lettura reale schede/sedute da Neon — lotto 503.
 *
 * Riusa il poster HttpURLConnection dell'accesso Neon e la config da
 * provider letto a ogni chiamata (JWT della sessione corrente; senza
 * sessione nessuna richiesta parte e l'esito dichiara NO_SESSION).
 * Scarico tutto-o-niente delle 6 tabelle: alla prima tabella rifiutata
 * o illeggibile l'esito e' FAILED con tabella/HTTP dichiarati e il
 * chiamante non applica nulla (dati locali invariati). L'applicazione
 * in locale (solo id assenti, WorkoutPullLogic.plansToApply /
 * sessionsToApply) la fa il chiamante coi record restituiti.
 */
class WorkoutPullHttpClient(
    private val configProvider: () -> NeonRestConfig,
    private val poster: NeonHttpPoster = HttpUrlConnectionNeonPoster,
) {
    fun fetch(): WorkoutPullResult {
        val config = configProvider()
        if (config.bearerToken.isBlank() || config.baseUrl.isBlank()) {
            return WorkoutPullResult(WorkoutPullOutcome.NO_SESSION)
        }
        val bodies = LinkedHashMap<String, String>()
        for (table in WorkoutSyncLogic.TABLES_IN_ORDER) {
            val request = WorkoutPullLogic.buildFetchRequest(config, table)
                ?: return WorkoutPullResult(WorkoutPullOutcome.NO_SESSION)
            val (status, body, _) = poster.execute(request)
            if (status == null || status !in 200..299 || body == null) {
                return WorkoutPullResult(
                    WorkoutPullOutcome.FAILED, failedTable = table, httpStatus = status,
                )
            }
            bodies[table] = body
        }
        val data = WorkoutPullLogic.assemble(bodies)
            ?: return WorkoutPullResult(
                WorkoutPullOutcome.FAILED, failedTable = "formato risposta", httpStatus = null,
            )
        return WorkoutPullResult(
            WorkoutPullOutcome.FETCHED,
            plans = data.plans, sessions = data.sessions, skippedRows = data.skippedRows,
            // Lotto 969: le righe manuali E107 contate da assemble
            // (manualRows) entrano nel totale sedute del risultato.
            manualSessionsFetched = data.manualRows,
        )
    }
}
