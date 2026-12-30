package it.evoluzione.evo4.data.sync

import it.evoluzione.evo4.data.remote.HttpUrlConnectionNeonPoster
import it.evoluzione.evo4.data.remote.NeonHttpPoster
import it.evoluzione.evo4.data.remote.NeonRestConfig
import it.evoluzione.evo4.ui.sessioni.MergedSession

/**
 * Invio/lettura reali delle sessioni manuali su Neon — lotto 963
 * (E107), gemello di WorkoutSyncHttpClient/WorkoutPullHttpClient e di
 * MealDeleteHttpClient (lotto 918): config da provider letto a ogni
 * chiamata (JWT della sessione corrente; senza sessione nessuna
 * richiesta parte e l'esito dichiara NO_SESSION), poster
 * HttpURLConnection condiviso, richieste costruite dalle logiche del
 * canale Pesi (WorkoutSyncLogic.buildUpsertRequest /
 * WorkoutPullLogic.buildFetchRequest sulla tabella workout_sessions).
 *
 * L'invio e' best-effort per disegno del chiamante: un fallimento NON
 * blocca mai la chiusura locale della sessione, resta dichiarato
 * nell'esito (FAILED con HTTP) e la riga si reinvia senza duplicati
 * (upsert su id deterministico).
 */
class ManualSessionSyncHttpClient(
    private val configProvider: () -> NeonRestConfig,
    private val poster: NeonHttpPoster = HttpUrlConnectionNeonPoster,
) {
    /** Invio della singola sessione appena chiusa. */
    fun push(session: MergedSession): ManualPushResult = pushAll(listOf(session))

    /** Invio in ordine di inizio; arresto alla prima riga rifiutata, esito onesto. */
    fun pushAll(sessions: List<MergedSession>): ManualPushResult {
        if (sessions.isEmpty()) return ManualPushResult(ManualPushOutcome.SENT, sentRows = 0, totalRows = 0)
        val config = configProvider()
        if (config.bearerToken.isBlank() || config.baseUrl.isBlank()) {
            return ManualPushResult(ManualPushOutcome.NO_SESSION, totalRows = sessions.size)
        }
        var sent = 0
        for (session in sessions.sortedBy { it.startSec }) {
            val (table, rowJson) = ManualSessionSyncLogic.serverRow(session)
            val request = WorkoutSyncLogic.buildUpsertRequest(config, table, rowJson)
                ?: return ManualPushResult(ManualPushOutcome.NO_SESSION, sentRows = sent, totalRows = sessions.size)
            val (status, _, _) = poster.execute(request)
            if (status == null || status !in 200..299) {
                return ManualPushResult(ManualPushOutcome.FAILED, sentRows = sent, totalRows = sessions.size, httpStatus = status)
            }
            sent++
        }
        return ManualPushResult(ManualPushOutcome.SENT, sentRows = sent, totalRows = sessions.size, httpStatus = 200)
    }

    /**
     * Lotto 976 (scheda n. 30, E113): DELETE della riga server di una
     * sessione manuale CANCELLATA da Nicola (id deterministico E107).
     * Best-effort per disegno del chiamante: a fallimento la tombstone
     * locale tiene la sessione nascosta e l'esito lo dichiara, mai un
     * allineamento inventato (ManualDeleteLogic.statusText).
     */
    fun delete(session: MergedSession): ManualDeleteResult {
        val config = configProvider()
        if (config.bearerToken.isBlank() || config.baseUrl.isBlank()) {
            return ManualDeleteResult(ManualDeleteOutcome.NO_SESSION, totalRows = 1)
        }
        val request = ManualDeleteLogic.buildDeleteRequest(config, session)
            ?: return ManualDeleteResult(ManualDeleteOutcome.NO_SESSION, totalRows = 1)
        val (status, _, _) = poster.execute(request)
        return if (status != null && status in 200..299) {
            ManualDeleteLogic.summarize(1, 1, status)
        } else {
            ManualDeleteLogic.summarize(0, 1, status)
        }
    }

    /**
     * Lotto 981 (E121, scheda n. 37): lettura degli esiti di
     * abbinamento dalla tabella server `session_matches`
     * (riconciliazione Worker). Best-effort come il resto del canale:
     * senza sessione nessuna richiesta parte (NO_SESSION); a lettura
     * fallita l'esito e' FAILED e la vista conserva il verdetto locale,
     * mai un esito server inventato.
     */
    fun fetchMatches(): SessionMatchPullResult {
        val config = configProvider()
        if (config.bearerToken.isBlank() || config.baseUrl.isBlank()) {
            return SessionMatchPullResult(SessionMatchPullOutcome.NO_SESSION)
        }
        val request = SessionMatchLogic.buildFetchRequest(config)
            ?: return SessionMatchPullResult(SessionMatchPullOutcome.NO_SESSION)
        val (status, body, _) = poster.execute(request)
        if (status == null || status !in 200..299 || body == null) {
            return SessionMatchPullResult(SessionMatchPullOutcome.FAILED, httpStatus = status)
        }
        val parsed = SessionMatchLogic.parseMatches(body)
            ?: return SessionMatchPullResult(SessionMatchPullOutcome.FAILED, httpStatus = status)
        return SessionMatchPullResult(
            SessionMatchPullOutcome.FETCHED,
            matches = parsed.matches, skippedRows = parsed.skippedRows, httpStatus = status,
        )
    }

    /** Lettura delle righe workout_sessions e selezione delle sole sessioni manuali E107. */
    fun fetch(): ManualPullResult {
        val config = configProvider()
        if (config.bearerToken.isBlank() || config.baseUrl.isBlank()) {
            return ManualPullResult(ManualPullOutcome.NO_SESSION)
        }
        val request = WorkoutPullLogic.buildFetchRequest(config, ManualSessionSyncLogic.TABLE)
            ?: return ManualPullResult(ManualPullOutcome.NO_SESSION)
        val (status, body, _) = poster.execute(request)
        if (status == null || status !in 200..299 || body == null) {
            return ManualPullResult(ManualPullOutcome.FAILED, httpStatus = status)
        }
        val parsed = ManualSessionSyncLogic.parseServerSessions(body)
            ?: return ManualPullResult(ManualPullOutcome.FAILED, httpStatus = status)
        return ManualPullResult(
            ManualPullOutcome.FETCHED,
            sessions = parsed.sessions, skippedRows = parsed.skippedRows, httpStatus = status,
        )
    }
}
