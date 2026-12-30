package it.evoluzione.evo4.data.sync

import it.evoluzione.evo4.data.model.WorkoutPlanRecord
import it.evoluzione.evo4.data.model.WorkoutSessionRecord
import it.evoluzione.evo4.data.remote.HttpUrlConnectionNeonPoster
import it.evoluzione.evo4.data.remote.NeonHttpPoster
import it.evoluzione.evo4.data.remote.NeonRestConfig

/**
 * Invio reale schede/sedute verso Neon — lotti 499/500.
 *
 * Riusa il poster HttpURLConnection dell'accesso Neon e la config da
 * provider letto a ogni chiamata (JWT della sessione corrente; senza
 * sessione nessuna richiesta parte e l'esito dichiara NO_SESSION).
 * Invio riga per riga in ordine FK stretto (WorkoutSyncLogic.allRows),
 * upsert merge-duplicates sulle PK client: il reinvio aggiorna, mai
 * duplica. Arresto alla prima riga rifiutata (protezione FK): le righe
 * accettate restano, l'esito dichiara PARZIALE con tabella e HTTP.
 * A invio completo, verifica dei conteggi riletti via Content-Range
 * (lotto 500): «inviato» si dichiara con verified=true solo se ogni
 * tabella riletta coincide col conteggio atteso.
 */
class WorkoutSyncHttpClient(
    private val configProvider: () -> NeonRestConfig,
    private val poster: NeonHttpPoster = HttpUrlConnectionNeonPoster,
) {
    fun send(plans: List<WorkoutPlanRecord>, sessions: List<WorkoutSessionRecord>): WorkoutSyncResult {
        val config = configProvider()
        val rows = WorkoutSyncLogic.allRows(plans, sessions)
        if (rows.isEmpty()) {
            return WorkoutSyncResult(WorkoutSyncOutcome.EMPTY, counts = WorkoutSyncLogic.rowCounts(plans, sessions))
        }
        if (config.bearerToken.isBlank() || config.baseUrl.isBlank()) {
            return WorkoutSyncResult(WorkoutSyncOutcome.NO_SESSION, totalRows = rows.size)
        }
        var sent = 0
        for ((table, rowJson) in rows) {
            val request = WorkoutSyncLogic.buildUpsertRequest(config, table, rowJson)
                ?: return WorkoutSyncResult(WorkoutSyncOutcome.NO_SESSION, sentRows = sent, totalRows = rows.size)
            val (status, _, _) = poster.execute(request)
            if (status == null || status !in 200..299) {
                val partial = WorkoutSyncLogic.summarize(sent, rows.size, table, status)
                return partial.copy(counts = WorkoutSyncLogic.rowCounts(plans, sessions))
            }
            sent++
        }
        val counts = WorkoutSyncLogic.rowCounts(plans, sessions)
        val done = WorkoutSyncLogic.summarize(sent, rows.size, null, 200)
        return done.copy(counts = counts, verified = verifyCounts(counts))
    }

    /**
     * Rilettura conteggi server per tabella: true solo se tutte
     * coincidono (lotto 500). Lotto 969 (T6-45 seconda meta'): prima
     * conta sul server le righe manuali E107 di workout_sessions
     * (secondo canale scrittore, non Room) e le somma all'atteso —
     * senza, la riga manuale faceva fallire la verifica a ogni giro
     * pur con invio completo. Se il conteggio manuale e' illeggibile
     * o fallisce: false, onesto (mai un via libera inventato).
     */
    fun verifyCounts(expected: Map<String, Int>): Boolean {
        val config = configProvider()
        if (config.bearerToken.isBlank() || config.baseUrl.isBlank()) return false
        val manualRequest = WorkoutManualCountLogic.buildManualCountRequest(config) ?: return false
        val (manualStatus, _, manualHeaders) = poster.execute(manualRequest)
        if (manualStatus == null || manualStatus !in 200..299) return false
        val manualRows = WorkoutSyncLogic.parseContentRangeTotal(manualHeaders["content-range"])
            ?: return false
        val adjusted = WorkoutManualCountLogic.expectedCounts(expected, manualRows)
        val actual = LinkedHashMap<String, Int?>()
        for (table in WorkoutSyncLogic.TABLES_IN_ORDER) {
            val request = WorkoutSyncLogic.buildCountRequest(config, table) ?: return false
            val (status, _, headers) = poster.execute(request)
            if (status == null || status !in 200..299) return false
            actual[table] = WorkoutSyncLogic.parseContentRangeTotal(headers["content-range"])
        }
        return WorkoutSyncLogic.countsMatch(adjusted, actual)
    }
}
