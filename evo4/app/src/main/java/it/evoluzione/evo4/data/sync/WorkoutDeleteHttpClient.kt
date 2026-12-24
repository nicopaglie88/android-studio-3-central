package it.evoluzione.evo4.data.sync

import it.evoluzione.evo4.data.model.WorkoutPlanRecord
import it.evoluzione.evo4.data.model.WorkoutSessionRecord
import it.evoluzione.evo4.data.remote.HttpUrlConnectionNeonPoster
import it.evoluzione.evo4.data.remote.NeonHttpPoster
import it.evoluzione.evo4.data.remote.SupabaseRestConfig

/**
 * Propagazione reale delle cancellazioni schede/sedute verso Neon — lotto 505.
 *
 * Riusa il poster HttpURLConnection dell'accesso Neon e la config da
 * provider letto a ogni chiamata (JWT della sessione corrente; senza
 * sessione nessuna richiesta parte e l'esito dichiara NO_SESSION).
 * Giro, nell'ordine:
 * 1. locale COMPLETAMENTE vuoto -> BLOCKED_EMPTY_LOCAL senza nessuna
 *    richiesta: un telefono nuovo/svuotato non cancella lo storico
 *    server (quel caso e' del ripristino, lotti 502/503);
 * 2. rilettura completa delle 6 tabelle (stesse GET del pull): alla
 *    prima tabella rifiutata o illeggibile l'esito e' FAILED e nessuna
 *    DELETE parte — istantanea incompleta, nessuna cancellazione;
 * 3. piano = chiavi server meno chiavi locali (WorkoutDeleteLogic),
 *    eseguito in ordine FK inverso; arresto alla prima DELETE
 *    rifiutata con esito PARTIAL/FAILED onesto (tabella + HTTP).
 *
 * Nel «Aggiorna» di Evoluzione questo giro gira DOPO l'invio completo
 * e PRIMA del ripristino: se il ripristino girasse prima,
 * reimporterebbe in locale le righe cancellate sul telefono e la
 * cancellazione non partirebbe mai.
 */
class WorkoutDeleteHttpClient(
    private val configProvider: () -> SupabaseRestConfig,
    private val poster: NeonHttpPoster = HttpUrlConnectionNeonPoster,
) {
    fun delete(
        plans: List<WorkoutPlanRecord>,
        sessions: List<WorkoutSessionRecord>,
    ): WorkoutDeleteResult {
        val config = configProvider()
        if (config.bearerToken.isBlank() || config.baseUrl.isBlank()) {
            return WorkoutDeleteResult(WorkoutDeleteOutcome.NO_SESSION)
        }
        if (plans.isEmpty() && sessions.isEmpty()) {
            return WorkoutDeleteResult(WorkoutDeleteOutcome.BLOCKED_EMPTY_LOCAL)
        }
        val bodies = LinkedHashMap<String, String>()
        for (table in WorkoutSyncLogic.TABLES_IN_ORDER) {
            val request = WorkoutPullLogic.buildFetchRequest(config, table)
                ?: return WorkoutDeleteResult(WorkoutDeleteOutcome.NO_SESSION)
            val (status, body, _) = poster.execute(request)
            if (status == null || status !in 200..299 || body == null) {
                return WorkoutDeleteResult(
                    WorkoutDeleteOutcome.FAILED, failedTable = table, httpStatus = status,
                )
            }
            bodies[table] = body
        }
        val server = WorkoutDeleteLogic.serverKeys(bodies)
            ?: return WorkoutDeleteResult(
                WorkoutDeleteOutcome.FAILED, failedTable = "formato risposta", httpStatus = null,
            )
        val ops = WorkoutDeleteLogic.plan(
            server.keys, WorkoutDeleteLogic.localKeys(plans, sessions),
        )
        if (ops.isEmpty()) {
            return WorkoutDeleteResult(WorkoutDeleteOutcome.NONE)
        }
        var deleted = 0
        for (op in ops) {
            val request = WorkoutDeleteLogic.buildDeleteRequest(config, op)
                ?: return WorkoutDeleteResult(WorkoutDeleteOutcome.NO_SESSION, deletedRows = deleted, totalRows = ops.size)
            val (status, _, _) = poster.execute(request)
            if (status == null || status !in 200..299) {
                return WorkoutDeleteLogic.summarize(deleted, ops.size, op.table, status)
            }
            deleted++
        }
        return WorkoutDeleteLogic.summarize(deleted, ops.size, null, 200)
    }
}
